"""基于 LangGraph StateGraph 的无状态自主 Agent 执行图（含长期记忆、沙箱、多子智能体与跨节点人工审批）。"""

import asyncio
import logging
import time
import uuid
from collections.abc import AsyncIterator
from typing import Any

from langgraph.graph import END, START, StateGraph

from agent_engine.config import EngineSettings
from agent_engine.knowledge.lightrag_service import StatelessLightRagService
from agent_engine.llm.openai_client import OpenAiCompatibleClient
from agent_engine.memory.memory_service import StatelessMemoryService
from agent_engine.plugins.tool_registry import RuntimeToolset
from agent_engine.sandbox.sandbox_manager import SandboxManager
from agent_engine.schemas.agent import (
    AgentChatRequest,
    AgentGraphState,
    ApprovalDecisionRequest,
    PendingApprovalSnapshot,
)
from agent_engine.schemas.common import ChatMessage, StreamChunk, ToolCallSpec
from agent_engine.schemas.memory import MemoryQueryRequest
from agent_engine.storage.database import ExternalDatabase
from agent_engine.storage.redis_bus import DistributedStreamBus

logger = logging.getLogger(__name__)


class ChunkEmitter:
    """单次运行期间统一编号并向本地 SSE 队列与跨节点 Redis 总线双写事件帧的发射器。"""

    def __init__(
        self,
        run_id: str,
        session_id: str,
        node_id: str,
        queue: asyncio.Queue[StreamChunk | None],
        stream_bus: DistributedStreamBus,
    ) -> None:
        self._run_id = run_id
        self._session_id = session_id
        self._node_id = node_id
        self._queue = queue
        self._bus = stream_bus
        self._seq = 0

    async def emit(
        self,
        event_type: str,
        delta: str | None = None,
        tool_name: str | None = None,
        tool_call_id: str | None = None,
        payload: dict[str, Any] | None = None,
    ) -> None:
        self._seq += 1
        chunk = StreamChunk(
            event_type=event_type,
            run_id=self._run_id,
            session_id=self._session_id,
            node_id=self._node_id,
            sequence=self._seq,
            delta=delta,
            tool_name=tool_name,
            tool_call_id=tool_call_id,
            payload=payload or {},
        )
        await self._queue.put(chunk)
        await self._bus.publish_chunk(chunk)


class StatelessAgentRunner:
    """无状态 LangGraph Agent 运行编排器。"""

    def __init__(
        self,
        settings: EngineSettings,
        db: ExternalDatabase,
        stream_bus: DistributedStreamBus,
        memory_service: StatelessMemoryService,
        sandbox_manager: SandboxManager,
        llm_client: OpenAiCompatibleClient,
        lightrag_service: StatelessLightRagService | None = None,
    ) -> None:
        self._settings = settings
        self._db = db
        self._bus = stream_bus
        self._memory = memory_service
        self._sandbox = sandbox_manager
        self._llm = llm_client
        self._lightrag = lightrag_service

    async def stream_run(self, request: AgentChatRequest) -> AsyncIterator[StreamChunk]:
        """启动一次全新的 Agent 流式对话，边运行 LangGraph 边向调用方输出 SSE 事件帧。"""
        run_id = request.run_id or f"run_{uuid.uuid4().hex[:12]}"

        # 队列用于在后台 LangGraph 图执行生产者协程与当前 FastAPI SSE 响应消费者协程之间按序传递事件帧；
        # None 作为结束哨兵，确保无论图正常结束还是抛异常，消费者都不会永久阻塞。
        queue: asyncio.Queue[StreamChunk | None] = asyncio.Queue()
        emitter = ChunkEmitter(
            run_id=run_id,
            session_id=request.session_id,
            node_id=self._settings.node_id,
            queue=queue,
            stream_bus=self._bus,
        )

        async def graph_producer() -> None:
            started_at = time.perf_counter()
            try:
                await emitter.emit("RUN_STARTED", payload={"agent_code": request.agent_code})
                toolset = await RuntimeToolset.build(
                    request, self._sandbox, self._llm, self._lightrag
                )
                history_messages = await self._memory.load_history(request.session_id)
                initial_turn_index = len(history_messages)

                compiled_graph = self._compile_graph(
                    request=request,
                    toolset=toolset,
                    emitter=emitter,
                    history_messages=history_messages,
                    initial_turn_index=initial_turn_index,
                    entry_node="prepare_context",
                    started_at=started_at,
                )
                init_state = AgentGraphState(
                    run_id=run_id,
                    session_id=request.session_id,
                    user_id=request.user_id,
                    space_id=request.space_id,
                    agent_code=request.agent_code,
                    max_iterations=request.max_iterations,
                )
                await compiled_graph.ainvoke(init_state)
            except Exception as exc:
                logger.exception("LangGraph Agent 运行异常 (run_id=%s)", run_id)
                await emitter.emit("RUN_ERROR", delta=str(exc), payload={"error": str(exc)})
            finally:
                # 生产者结束时必须向队列放入 None 哨兵，通知下方消费循环退出。
                await queue.put(None)

        # 启动后台协程异步驱动 LangGraph 状态图，当前协程立即进入消费循环逐帧向外 yield SSE 事件。
        producer_task = asyncio.create_task(graph_producer())
        try:
            while True:
                item = await queue.get()
                if item is None:
                    break
                yield item
        finally:
            # 若客户端中途主动断开 HTTP 连接，等待或取消后台生产任务，避免遗留未回收的孤儿协程。
            if not producer_task.done():
                producer_task.cancel()
            await asyncio.gather(producer_task, return_exceptions=True)

    async def stream_resume_approval(self, decision: ApprovalDecisionRequest) -> AsyncIterator[StreamChunk]:
        """从外部数据库读取人工审批挂起快照并在当前节点无缝恢复 LangGraph 执行（支持跨节点恢复）。"""
        snapshot = await self._db.pop_approval_snapshot(decision.run_id)
        if snapshot is None:
            err_chunk = StreamChunk(
                event_type="RUN_ERROR",
                run_id=decision.run_id,
                session_id=decision.session_id,
                node_id=self._settings.node_id,
                sequence=1,
                delta=f"未找到待审批的挂起任务快照: {decision.run_id}",
            )
            yield err_chunk
            return

        # 同样使用带 None 哨兵的异步队列桥接后台恢复执行的 LangGraph 生产者与当前 SSE 消费者。
        queue: asyncio.Queue[StreamChunk | None] = asyncio.Queue()
        emitter = ChunkEmitter(
            run_id=snapshot.run_id,
            session_id=snapshot.session_id,
            node_id=self._settings.node_id,
            queue=queue,
            stream_bus=self._bus,
        )

        async def resume_producer() -> None:
            started_at = time.perf_counter()
            try:
                await emitter.emit(
                    "RUN_STARTED",
                    payload={"resumed": True, "approved": decision.approved, "comment": decision.comment},
                )
                req = snapshot.request
                toolset = await RuntimeToolset.build(
                    req, self._sandbox, self._llm, self._lightrag
                )
                resumed_messages = list(snapshot.messages)
                pending_calls = list(snapshot.pending_tool_calls)

                # 若用户拒绝执行高危工具，直接构造拒绝结果消息喂回模型生成礼貌说明，不执行真实工具。
                if not decision.approved:
                    for tc in pending_calls:
                        reject_text = f"用户拒绝了执行工具 {tc.tool_name}。审批备注：{decision.comment or '无'}"
                        resumed_messages.append(
                            ChatMessage(
                                role="tool",
                                content=reject_text,
                                tool_call_id=tc.call_id,
                                name=tc.tool_name,
                            )
                        )
                        await emitter.emit(
                            "TOOL_CALL_RESULT",
                            delta=reject_text,
                            tool_name=tc.tool_name,
                            tool_call_id=tc.call_id,
                            payload={"approved": False},
                        )
                    pending_calls = []

                compiled_graph = self._compile_graph(
                    request=req,
                    toolset=toolset,
                    emitter=emitter,
                    history_messages=[],
                    initial_turn_index=snapshot.initial_turn_index,
                    entry_node="execute_tools" if decision.approved else "reason_with_llm",
                    started_at=started_at,
                )
                init_state = AgentGraphState(
                    run_id=snapshot.run_id,
                    session_id=snapshot.session_id,
                    user_id=req.user_id,
                    space_id=req.space_id,
                    agent_code=req.agent_code,
                    messages=resumed_messages,
                    pending_tool_calls=pending_calls,
                    iteration=snapshot.iteration,
                    max_iterations=req.max_iterations,
                )
                await compiled_graph.ainvoke(init_state)
            except Exception as exc:
                logger.exception("恢复审批任务运行异常 (run_id=%s)", snapshot.run_id)
                await emitter.emit("RUN_ERROR", delta=str(exc), payload={"error": str(exc)})
            finally:
                await queue.put(None)

        producer_task = asyncio.create_task(resume_producer())
        try:
            while True:
                item = await queue.get()
                if item is None:
                    break
                yield item
        finally:
            if not producer_task.done():
                producer_task.cancel()
            await asyncio.gather(producer_task, return_exceptions=True)

    def _compile_graph(
        self,
        request: AgentChatRequest,
        toolset: RuntimeToolset,
        emitter: ChunkEmitter,
        history_messages: list[ChatMessage],
        initial_turn_index: int,
        entry_node: str,
        started_at: float,
    ) -> Any:
        """构建并编译单次请求的 LangGraph StateGraph。"""

        async def prepare_context(state: AgentGraphState) -> dict[str, Any]:
            retrieved_notes: list[str] = []
            if request.enable_long_term_memory:
                mem_res = await self._memory.query_memory(
                    MemoryQueryRequest(
                        space_id=request.space_id,
                        agent_code=request.agent_code,
                        user_id=request.user_id,
                        query=request.query,
                        top_k=4,
                    )
                )
                for rec in mem_res.semantic_memories:
                    retrieved_notes.append(f"- [历史记忆] {rec.content}")
                for tri in mem_res.graph_triples:
                    retrieved_notes.append(f"- [知识图谱] {tri.source_entity} --({tri.relation})--> {tri.target_entity}")

                if retrieved_notes:
                    await emitter.emit(
                        "MEMORY_RETRIEVED",
                        payload={
                            "semantic_count": len(mem_res.semantic_memories),
                            "graph_count": len(mem_res.graph_triples),
                            "preview": retrieved_notes[:5],
                        },
                    )

            sys_prompt = self._build_system_prompt(request, retrieved_notes)
            assembled_messages: list[ChatMessage] = [ChatMessage(role="system", content=sys_prompt)]
            for hist_msg in history_messages:
                if hist_msg.role != "system":
                    assembled_messages.append(hist_msg)

            user_content = request.query
            if request.uploaded_files:
                file_list = ", ".join(f"/workspace/{name}" for name in request.uploaded_files)
                user_content += f"\n\n[系统提示：用户已在沙箱工作区上传文件：{file_list}]"
            assembled_messages.append(ChatMessage(role="user", content=user_content))

            return {
                "messages": assembled_messages,
                "retrieved_memories": retrieved_notes,
            }

        async def reason_with_llm(state: AgentGraphState) -> dict[str, Any]:
            if await self._bus.is_stopped(state.run_id):
                return {"stopped": True, "pending_tool_calls": []}

            openai_tools = toolset.openai_tools()
            assistant_msg = ChatMessage(role="assistant", content="")

            async for delta in self._llm.stream_chat(
                model=request.model,
                messages=state.messages,
                tools=openai_tools or None,
            ):
                if await self._bus.is_stopped(state.run_id):
                    return {"stopped": True, "pending_tool_calls": []}

                if delta.reasoning_delta:
                    await emitter.emit("THINKING_DELTA", delta=delta.reasoning_delta)
                if delta.content_delta:
                    await emitter.emit("TEXT_DELTA", delta=delta.content_delta)
                if delta.final_message is not None:
                    assistant_msg = delta.final_message

            updated_messages = list(state.messages) + [assistant_msg]
            return {
                "messages": updated_messages,
                "pending_tool_calls": assistant_msg.tool_calls,
                "iteration": state.iteration + 1,
                "final_answer": assistant_msg.content or state.final_answer,
            }

        async def suspend_for_approval(state: AgentGraphState) -> dict[str, Any]:
            snapshot = PendingApprovalSnapshot(
                run_id=state.run_id,
                session_id=state.session_id,
                request=request,
                messages=state.messages,
                pending_tool_calls=state.pending_tool_calls,
                iteration=state.iteration,
                initial_turn_index=initial_turn_index,
            )
            await self._db.save_approval_snapshot(snapshot)
            await emitter.emit(
                "APPROVAL_REQUIRED",
                payload={
                    "run_id": state.run_id,
                    "tool_calls": [tc.model_dump() for tc in state.pending_tool_calls],
                },
            )
            return {"waiting_approval": True}

        async def execute_tools(state: AgentGraphState) -> dict[str, Any]:
            updated_messages = list(state.messages)
            generated_files = list(state.generated_files)
            executed_tool_count = state.tool_call_count

            for tc in state.pending_tool_calls:
                if await self._bus.is_stopped(state.run_id):
                    return {
                        "stopped": True,
                        "pending_tool_calls": [],
                        "tool_call_count": executed_tool_count,
                    }

                await emitter.emit(
                    "TOOL_CALL_START",
                    tool_name=tc.tool_name,
                    tool_call_id=tc.call_id,
                    payload={"arguments": tc.arguments},
                )
                outcome = await toolset.execute(tc.tool_name, tc.arguments)
                executed_tool_count += 1
                await emitter.emit(
                    "TOOL_CALL_RESULT",
                    delta=outcome.output_text,
                    tool_name=tc.tool_name,
                    tool_call_id=tc.call_id,
                )

                for file_info in outcome.created_files:
                    generated_files.append(file_info.relative_path)
                    await emitter.emit(
                        "FILE_ARTIFACT",
                        payload=file_info.model_dump(),
                    )

                updated_messages.append(
                    ChatMessage(
                        role="tool",
                        content=outcome.output_text,
                        tool_call_id=tc.call_id,
                        name=tc.tool_name,
                    )
                )

            return {
                "messages": updated_messages,
                "pending_tool_calls": [],
                "generated_files": generated_files,
                "tool_call_count": executed_tool_count,
            }

        async def persist_turn(state: AgentGraphState) -> dict[str, Any]:
            # 跳过首条 system 提示词与历史消息，仅把本轮新产生的对话记录持久化回外部数据库
            non_sys = [m for m in state.messages if m.role != "system"]
            new_turn_msgs = non_sys[initial_turn_index:]
            await self._memory.save_turn_messages(
                session_id=state.session_id,
                space_id=state.space_id,
                agent_code=state.agent_code,
                user_id=state.user_id,
                messages=new_turn_msgs,
            )

            if request.enable_long_term_memory and state.final_answer and not state.stopped:
                await self._memory.auto_memorize_dialogue(
                    space_id=state.space_id,
                    agent_code=state.agent_code,
                    user_id=state.user_id,
                    user_query=request.query,
                    assistant_answer=state.final_answer,
                )

            duration_ms = max(1, int((time.perf_counter() - started_at) * 1000))
            turn_chars = sum(len(m.content) + len(m.reasoning_content or "") for m in new_turn_msgs)
            estimated_tokens = max(1, turn_chars // 2)

            await emitter.emit(
                "RUN_FINISHED",
                payload={
                    "stopped": state.stopped,
                    "iterations": state.iteration,
                    "tool_call_count": state.tool_call_count,
                    "duration_ms": duration_ms,
                    "estimated_tokens": estimated_tokens,
                    "engine_node_id": self._settings.node_id,
                    "generated_files": state.generated_files,
                    "final_answer": state.final_answer,
                },
            )
            return {}

        def route_after_llm(state: AgentGraphState) -> str:
            if state.stopped or not state.pending_tool_calls or state.iteration >= state.max_iterations:
                return "persist_turn"
            for tc in state.pending_tool_calls:
                if toolset.requires_approval(tc.tool_name):
                    return "suspend_for_approval"
            return "execute_tools"

        graph = StateGraph(AgentGraphState)
        graph.add_node("prepare_context", prepare_context)
        graph.add_node("reason_with_llm", reason_with_llm)
        graph.add_node("suspend_for_approval", suspend_for_approval)
        graph.add_node("execute_tools", execute_tools)
        graph.add_node("persist_turn", persist_turn)

        if entry_node == "prepare_context":
            graph.add_edge(START, "prepare_context")
            graph.add_edge("prepare_context", "reason_with_llm")
        else:
            # 审批恢复（批准 -> execute_tools，拒绝 -> reason_with_llm）直接切入目标节点，避免重复拼接首轮消息。
            graph.add_edge(START, entry_node)

        graph.add_conditional_edges(
            "reason_with_llm",
            route_after_llm,
            {
                "suspend_for_approval": "suspend_for_approval",
                "execute_tools": "execute_tools",
                "persist_turn": "persist_turn",
            },
        )
        graph.add_edge("execute_tools", "reason_with_llm")
        graph.add_edge("suspend_for_approval", END)
        graph.add_edge("persist_turn", END)
        return graph.compile()

    def _build_system_prompt(self, request: AgentChatRequest, retrieved_notes: list[str]) -> str:
        sections: list[str] = [request.system_prompt.strip()]

        if request.variables:
            var_lines = [f"- {k}: {v}" for k, v in request.variables.items()]
            sections.append("## 会话变量\n" + "\n".join(var_lines))

        if request.skills:
            skill_blocks: list[str] = []
            for sk in request.skills:
                md_text = sk.skill_markdown.strip()
                if not md_text:
                    skill_file = self._sandbox.skills_root / sk.skill_code / "SKILL.md"
                    if skill_file.is_file():
                        md_text = skill_file.read_text(encoding="utf-8")
                skill_blocks.append(f"### 技能: {sk.name} ({sk.skill_code})\n{md_text or sk.description}")
            sections.append("## 已挂载技能规范 (Skills)\n" + "\n\n".join(skill_blocks))

        if request.knowledge_snippets:
            kb_lines = [f"- [{item.source}] {item.content}" for item in request.knowledge_snippets]
            sections.append("## 知识库参考片段\n" + "\n".join(kb_lines))

        if retrieved_notes:
            sections.append("## 相关长期记忆\n" + "\n".join(retrieved_notes))

        if request.enable_sandbox:
            sections.append(
                "## 沙箱工作区约定\n"
                "你的专属文件工作区位于 `/workspace`，公共技能只读目录位于 `/skills`。\n"
                "编辑 `skill.json` 等文件请使用 `sandbox_write_file`，打包技能 ZIP 请优先使用 `sandbox_pack_skill_zip`。"
            )

        return "\n\n".join(sections)
