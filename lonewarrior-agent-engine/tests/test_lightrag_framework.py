"""验证官方 lightrag-hku 框架在无状态引擎中的文档入库、五种模式检索及 Agent 工具调用。"""

import json
from pathlib import Path

from httpx import ASGITransport, AsyncClient

from agent_engine.config import EngineSettings
from agent_engine.main import create_app


async def test_lightrag_insert_five_modes_and_agent_tool(tmp_path: Path) -> None:
    """覆盖 LightRAG 入库建图、naive/local/global/hybrid/mix 五模式查询、工作区发现与 Agent 工具协同。"""
    storage_dir = tmp_path / "shared_lightrag"
    db_file = tmp_path / "lightrag_state.db"
    settings = EngineSettings(
        node_id="test-lightrag-node",
        database_url=f"sqlite+aiosqlite:///{db_file}",
        shared_storage_root=str(storage_dir),
        sandbox_mode="local_sticky",
    )
    app = create_app(settings)

    async with app.router.lifespan_context(app):
        transport = ASGITransport(app=app)
        async with AsyncClient(transport=transport, base_url="http://test") as client:
            # 1. 向 LightRAG 框架写入两篇带有清晰实体与关系的企业领域文档
            insert_resp_1 = await client.post(
                "/api/v1/lightrag/insert",
                json={
                    "space_id": "risk-team",
                    "kb_code": "arch_spec_kb",
                    "doc_id": "doc_gateway_01",
                    "title": "分布式网关粘性路由规范",
                    "content": (
                        "LoneWarrior平台通过Nginx网关连接无状态LangGraph引擎集群。"
                        "Nginx网关采用一致性哈希策略按session_id将流式SSE请求绑定到同一沙箱节点。"
                    ),
                },
            )
            assert insert_resp_1.status_code == 200
            assert insert_resp_1.json()["status"] == "INDEXED"

            insert_resp_2 = await client.post(
                "/api/v1/lightrag/insert",
                json={
                    "space_id": "risk-team",
                    "kb_code": "arch_spec_kb",
                    "doc_id": "doc_memory_02",
                    "title": "长期记忆与知识图谱规范",
                    "content": (
                        "无状态引擎将会话状态持久化到PostgreSQL数据库，将长期知识图谱三元组存储在Neo4j图数据库，"
                        "并使用Redis总线支持跨节点停止与断线重连。"
                    ),
                },
            )
            assert insert_resp_2.status_code == 200

            # 2. 验证共享存储工作区发现接口
            ws_resp = await client.get("/api/v1/lightrag/workspaces", params={"space_id": "risk-team"})
            assert ws_resp.status_code == 200
            workspaces = ws_resp.json()
            assert len(workspaces) == 1
            assert workspaces[0]["kb_code"] == "arch_spec_kb"
            assert len(workspaces[0]["storage_files"]) > 0

            # 3. 逐一验证 LightRAG 支持的五种检索模式：naive / local / global / hybrid / mix
            for mode in ("naive", "local", "global", "hybrid", "mix"):
                q_resp = await client.post(
                    "/api/v1/lightrag/query",
                    json={
                        "space_id": "risk-team",
                        "kb_codes": ["arch_spec_kb"],
                        "query": "LoneWarrior平台的Nginx网关和LangGraph引擎是如何协同的？",
                        "mode": mode,
                        "only_need_context": False,
                    },
                )
                assert q_resp.status_code == 200, f"Mode {mode} failed: {q_resp.text}"
                body = q_resp.json()
                assert body["mode"] == mode
                assert "召回图谱实体/关系与文档切片" in body["answer"]
                assert ("Nginx" in body["answer"]) or ("LangGraph" in body["answer"])

            # 4. 验证 Agent 绑定 kb_codes 后自动挂载并调用 lightrag_knowledge_query 工具
            tool_trigger_query = (
                '[CALL_TOOL: lightrag_knowledge_query {"query": "Nginx网关粘性路由", "mode": "hybrid"}]'
            )
            chat_resp = await client.post(
                "/api/v1/agent/chat/stream",
                json={
                    "space_id": "risk-team",
                    "agent_code": "arch-assistant",
                    "session_id": "sess_rag_01",
                    "user_id": "u_admin",
                    "query": tool_trigger_query,
                    "kb_codes": ["arch_spec_kb"],
                    "lightrag_mode": "hybrid",
                    "model": {
                        "provider": "MOCK",
                        "model_name": "mock-chat",
                        "base_url": "mock://local",
                    },
                },
            )
            assert chat_resp.status_code == 200
            events = [
                json.loads(line.removeprefix("data:").strip())
                for line in chat_resp.text.splitlines()
                if line.startswith("data:")
            ]
            tool_results = [e for e in events if e["event_type"] == "TOOL_CALL_RESULT"]
            assert len(tool_results) == 1
            assert tool_results[0]["tool_name"] == "lightrag_knowledge_query"
            assert len(tool_results[0]["delta"] or "") > 10
