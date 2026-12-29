"""无状态 AI Agent 与工作流能力引擎对外开放的全部 HTTP / SSE 接口。"""

from collections.abc import AsyncIterator
from typing import Any

from fastapi import APIRouter, File, Form, HTTPException, Query, Request, UploadFile
from fastapi.responses import FileResponse, StreamingResponse

from agent_engine.plugins.api_executor import execute_api_tool
from agent_engine.sandbox.sandbox_manager import SandboxAccessDeniedError
from agent_engine.schemas.agent import AgentChatRequest, ApprovalDecisionRequest, StopRunRequest
from agent_engine.schemas.common import ChatMessage, ModelPingRequest, ModelPingResult, StreamChunk
from agent_engine.schemas.lightrag_kb import (
    LightRagGraphSnapshot,
    LightRagInsertRequest,
    LightRagInsertResult,
    LightRagQueryRequest,
    LightRagQueryResult,
    LightRagWorkspaceItem,
)
from agent_engine.schemas.memory import (
    GraphRelationTriple,
    MemoryIngestRequest,
    MemoryQueryRequest,
    MemoryQueryResult,
    MemoryRecord,
)
from agent_engine.schemas.plugin import (
    SkillMaterializeRequest,
    SkillPackageExtractResult,
    ToolDebugRequest,
)
from agent_engine.schemas.sandbox import SandboxDownloadRequest, SandboxFileInfo, SandboxFilePreview
from agent_engine.schemas.workflow import WorkflowRunRequest

router = APIRouter(prefix="/api/v1")

SSE_HEADERS = {
    "Cache-Control": "no-cache, no-transform",
    "Connection": "keep-alive",
    "X-Accel-Buffering": "no",
}


async def _to_sse_bytes(chunks: AsyncIterator[StreamChunk]) -> AsyncIterator[bytes]:
    async for chunk in chunks:
        yield chunk.to_sse_line().encode("utf-8")


@router.get("/health")
async def health_check(request: Request) -> dict[str, Any]:
    """健康检查与实例身份探针（便于验证 Nginx 负载均衡与 Sticky Session 路由命中节点）。"""
    container = request.app.state.container
    return {
        "status": "UP",
        "node_id": container.settings.node_id,
        "sandbox_mode": container.settings.sandbox_mode,
        "neo4j_enabled": container.neo4j_store.enabled,
        "redis_enabled": container.settings.redis_url is not None,
        "lightrag_enabled": True,
    }


@router.post("/agent/chat/stream")
async def agent_chat_stream(payload: AgentChatRequest, request: Request) -> StreamingResponse:
    """无状态 LangGraph Agent 流式对话 SSE 入口。"""
    container = request.app.state.container
    stream = container.agent_runner.stream_run(payload)
    headers = dict(SSE_HEADERS)
    headers["X-Engine-Node"] = container.settings.node_id
    return StreamingResponse(_to_sse_bytes(stream), media_type="text/event-stream", headers=headers)


@router.post("/workflow/run/stream")
async def workflow_run_stream(payload: WorkflowRunRequest, request: Request) -> StreamingResponse:
    """无状态动态 DAG 工作流流式执行 SSE 入口（替代重型 Agent Studio 运行时）。"""
    container = request.app.state.container
    stream = container.workflow_runner.stream_workflow(payload)
    headers = dict(SSE_HEADERS)
    headers["X-Engine-Node"] = container.settings.node_id
    return StreamingResponse(_to_sse_bytes(stream), media_type="text/event-stream", headers=headers)


@router.post("/runtime/stop")
async def stop_running_task(payload: StopRunRequest, request: Request) -> dict[str, Any]:
    """跨节点停止指定 run_id 的 Agent 或工作流任务（通过外部 Redis 广播停止标志）。"""
    container = request.app.state.container
    await container.stream_bus.mark_stopped(payload.run_id)
    return {"stopped": True, "run_id": payload.run_id, "handled_by_node": container.settings.node_id}


@router.get("/runtime/reconnect")
async def reconnect_stream(
    request: Request,
    run_id: str = Query(min_length=1),
    after_sequence: int = Query(default=-1),
) -> StreamingResponse:
    """客户端断线重连：从外部 Redis 重放 after_sequence 之后的历史 SSE 帧并续接实时流。"""
    container = request.app.state.container
    stream = container.stream_bus.replay_and_subscribe(run_id=run_id, after_sequence=after_sequence)
    headers = dict(SSE_HEADERS)
    headers["X-Engine-Node"] = container.settings.node_id
    return StreamingResponse(_to_sse_bytes(stream), media_type="text/event-stream", headers=headers)


@router.post("/runtime/approval")
async def decide_approval(payload: ApprovalDecisionRequest, request: Request) -> StreamingResponse:
    """人工审批决策并从外部数据库快照跨节点无缝恢复 LangGraph 图执行。"""
    container = request.app.state.container
    stream = container.agent_runner.stream_resume_approval(payload)
    headers = dict(SSE_HEADERS)
    headers["X-Engine-Node"] = container.settings.node_id
    return StreamingResponse(_to_sse_bytes(stream), media_type="text/event-stream", headers=headers)


@router.post("/sandbox/upload", response_model=SandboxFileInfo)
async def upload_sandbox_file(
    request: Request,
    agent_code: str = Form(min_length=1),
    user_id: str = Form(min_length=1),
    session_id: str = Form(min_length=1),
    file: UploadFile = File(...),
) -> SandboxFileInfo:
    """上传附件到当前用户+会话隔离的沙箱工作区（AI 在 /workspace 下可直接读取）。"""
    container = request.app.state.container
    content = await file.read()
    try:
        return await container.sandbox_manager.save_uploaded_file(
            agent_code=agent_code,
            user_id=user_id,
            session_id=session_id,
            file_name=file.filename or "uploaded.bin",
            content=content,
        )
    except SandboxAccessDeniedError as exc:
        raise HTTPException(status_code=403, detail=str(exc)) from exc


@router.get("/sandbox/files", response_model=list[SandboxFileInfo])
async def list_sandbox_files(
    request: Request,
    agent_code: str = Query(min_length=1),
    user_id: str = Query(min_length=1),
    session_id: str = Query(min_length=1),
) -> list[SandboxFileInfo]:
    """查询当前用户专属沙箱工作区内的全部文件列表。"""
    container = request.app.state.container
    return container.sandbox_manager.list_workspace_files(agent_code, user_id, session_id)


@router.post("/sandbox/download")
async def download_sandbox_file(payload: SandboxDownloadRequest, request: Request) -> FileResponse:
    """在严格沙箱白名单门禁保护下安全下载 AI 生成的报表或打包的 Skill ZIP。"""
    container = request.app.state.container
    try:
        target = container.sandbox_manager.resolve_sandbox_path(
            agent_code=payload.agent_code,
            user_id=payload.user_id,
            session_id=payload.session_id,
            raw_path=payload.file_path,
            allow_skills_readonly=True,
        )
    except SandboxAccessDeniedError as exc:
        raise HTTPException(status_code=403, detail=str(exc)) from exc

    if not target.is_file():
        raise HTTPException(status_code=404, detail=f"沙箱文件不存在: {payload.file_path}")

    return FileResponse(
        path=str(target),
        filename=target.name,
        media_type="application/octet-stream",
    )


@router.get("/sandbox/preview", response_model=SandboxFilePreview)
async def preview_sandbox_file(
    request: Request,
    agent_code: str = Query(min_length=1),
    user_id: str = Query(min_length=1),
    session_id: str = Query(min_length=1),
    file_path: str = Query(min_length=1),
    max_bytes: int = Query(default=65536, ge=1024, le=262144),
) -> SandboxFilePreview:
    """在沙箱白名单门禁保护下安全在线预览文件内容（支持 CSV/JSON/Markdown/代码/文本与二进制识别）。"""
    container = request.app.state.container
    try:
        return await container.sandbox_manager.preview_file(
            agent_code=agent_code,
            user_id=user_id,
            session_id=session_id,
            file_path=file_path,
            max_bytes=max_bytes,
        )
    except SandboxAccessDeniedError as exc:
        raise HTTPException(status_code=403, detail=str(exc)) from exc
    except FileNotFoundError as exc:
        raise HTTPException(status_code=404, detail=str(exc)) from exc


@router.post("/models/ping", response_model=ModelPingResult)
async def ping_llm_model(payload: ModelPingRequest, request: Request) -> ModelPingResult:
    """探测大模型端点的连通性与首轮往返响应延迟。"""
    container = request.app.state.container
    return await container.llm_client.ping_model(
        model=payload.model,
        prompt=payload.prompt,
        node_id=container.settings.node_id,
    )


@router.post("/memory/ingest", response_model=MemoryRecord)
async def ingest_long_term_memory(payload: MemoryIngestRequest, request: Request) -> MemoryRecord:
    """向外部数据库与 Neo4j 写入长期记忆。"""
    container = request.app.state.container
    return await container.memory_service.ingest_memory(payload)


@router.post("/memory/query", response_model=MemoryQueryResult)
async def query_long_term_memory(payload: MemoryQueryRequest, request: Request) -> MemoryQueryResult:
    """双路检索外部长期记忆（语义相似度 + Neo4j 知识图谱）。"""
    container = request.app.state.container
    return await container.memory_service.query_memory(payload)


@router.get("/memory/graph", response_model=list[GraphRelationTriple])
async def get_memory_graph(
    request: Request,
    space_id: str = Query(default="default"),
    agent_code: str = Query(min_length=1),
    user_id: str = Query(min_length=1),
) -> list[GraphRelationTriple]:
    """查询外部 Neo4j 知识图谱三元组快照，供管理平台前端可视化渲染。"""
    container = request.app.state.container
    return await container.memory_service.get_graph_snapshot(space_id, agent_code, user_id)


@router.post("/tools/debug")
async def debug_api_tool(payload: ToolDebugRequest) -> dict[str, Any]:
    """管理平台工具中心在线单步调试外部 API 插件。"""
    output = await execute_api_tool(payload.tool, payload.arguments)
    return {"tool_name": payload.tool.name, "result": output}


@router.post("/lightrag/insert", response_model=LightRagInsertResult)
async def insert_lightrag_document(payload: LightRagInsertRequest, request: Request) -> LightRagInsertResult:
    """将知识库文档写入 LightRAG 框架，自动完成切片向量化与实体关系知识图谱构建。"""
    container = request.app.state.container
    return await container.lightrag_service.insert_document(payload)


@router.post("/lightrag/query", response_model=LightRagQueryResult)
async def query_lightrag_knowledge(payload: LightRagQueryRequest, request: Request) -> LightRagQueryResult:
    """基于 LightRAG 框架执行五种模式（naive / local / global / hybrid / mix）知识图谱检索。"""
    container = request.app.state.container
    try:
        return await container.lightrag_service.query_knowledge(payload)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc


@router.get("/lightrag/workspaces", response_model=list[LightRagWorkspaceItem])
async def list_lightrag_workspaces(
    request: Request,
    space_id: str = Query(default="default"),
) -> list[LightRagWorkspaceItem]:
    """发现当前空间在共享存储卷上已构建索引的全部 LightRAG 知识库工作区。"""
    container = request.app.state.container
    return container.lightrag_service.list_workspaces(space_id)


@router.get("/lightrag/graph", response_model=LightRagGraphSnapshot)
async def get_lightrag_graph_snapshot(
    request: Request,
    space_id: str = Query(default="default"),
    kb_code: str = Query(min_length=1),
    max_nodes: int = Query(default=80, ge=5, le=200),
) -> LightRagGraphSnapshot:
    """导出指定知识库工作区的 LightRAG 实体关系图谱拓扑节点与连线。"""
    container = request.app.state.container
    return await container.lightrag_service.export_graph_snapshot(
        space_id=space_id,
        kb_code=kb_code,
        max_nodes=max_nodes,
    )


@router.get("/sessions/{session_id}/messages", response_model=list[ChatMessage])
async def get_session_messages(
    session_id: str,
    request: Request,
    limit: int = Query(default=100, ge=1, le=500),
) -> list[ChatMessage]:
    """查询外部数据库已持久化的多轮会话历史消息（供前端切换会话或刷新后完整回显）。"""
    container = request.app.state.container
    return await container.memory_service.load_history(session_id=session_id, limit=limit)


@router.delete("/sessions/{session_id}")
async def delete_session_history(session_id: str, request: Request) -> dict[str, Any]:
    """清理指定会话在外部数据库中的消息记录与残留审批断点快照。"""
    container = request.app.state.container
    deleted_count = await container.memory_service.delete_session(session_id=session_id)
    return {"deleted": True, "session_id": session_id, "deleted_messages": deleted_count}


@router.post("/skills/sync-md")
async def sync_skill_markdown(payload: SkillMaterializeRequest, request: Request) -> dict[str, str]:
    """将纯文本 SKILL.md 同步物化到共享存储 /skills/<skill_code>/SKILL.md。"""
    container = request.app.state.container
    try:
        skill_dir = await container.sandbox_manager.materialize_skill_markdown(
            skill_code=payload.skill_code,
            skill_markdown=payload.skill_markdown,
        )
    except SandboxAccessDeniedError as exc:
        raise HTTPException(status_code=403, detail=str(exc)) from exc
    return {"skill_code": payload.skill_code, "storage_dir": str(skill_dir)}


@router.post("/skills/upload-zip", response_model=SkillPackageExtractResult)
async def upload_skill_zip(
    request: Request,
    skill_code: str = Form(min_length=1),
    file: UploadFile = File(...),
) -> SkillPackageExtractResult:
    """安全解压上传的 Skill ZIP 包至共享存储 /skills/<skill_code>/ 并返回 SKILL.md 与目录树。"""
    container = request.app.state.container
    zip_bytes = await file.read()
    try:
        skill_md, file_tree, skill_dir = await container.sandbox_manager.extract_skill_zip(
            skill_code=skill_code,
            zip_bytes=zip_bytes,
        )
    except SandboxAccessDeniedError as exc:
        raise HTTPException(status_code=403, detail=str(exc)) from exc
    except Exception as exc:
        raise HTTPException(status_code=400, detail=f"Skill ZIP 解析失败: {exc}") from exc

    return SkillPackageExtractResult(
        skill_code=skill_code,
        skill_markdown=skill_md,
        file_tree=file_tree,
        storage_dir=str(skill_dir),
        node_id=container.settings.node_id,
    )
