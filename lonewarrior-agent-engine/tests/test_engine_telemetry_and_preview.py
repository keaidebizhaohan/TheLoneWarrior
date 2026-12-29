"""覆盖引擎扩展能力的单测：运行遥测指标、大模型测活、LightRAG 图谱拓扑导出及沙箱文件安全在线预览。"""

import io
import json
import zipfile
from pathlib import Path

from httpx import ASGITransport, AsyncClient

from agent_engine.config import EngineSettings
from agent_engine.main import create_app


async def test_model_ping_and_telemetry_in_agent_and_workflow(tmp_path: Path) -> None:
    """验证模型测活接口及 Agent / Workflow 运行完成帧携带的遥测耗时与工具调用统计。"""
    settings = EngineSettings(
        node_id="node-telemetry-01",
        database_url=f"sqlite+aiosqlite:///{tmp_path / 'state.db'}",
        shared_storage_root=str(tmp_path / "shared"),
        sandbox_mode="local_sticky",
    )
    app = create_app(settings)

    async with app.router.lifespan_context(app):
        transport = ASGITransport(app=app)
        async with AsyncClient(transport=transport, base_url="http://test") as client:
            # 1. 模型测活（mock://local 可达 & 非法本地端口返回 reachable=False）
            ping_ok = await client.post(
                "/api/v1/models/ping",
                json={
                    "model": {"provider": "MOCK", "model_name": "mock-chat", "base_url": "mock://local"},
                },
            )
            assert ping_ok.status_code == 200
            ping_data = ping_ok.json()
            assert ping_data["reachable"] is True
            assert ping_data["latency_ms"] >= 1
            assert ping_data["node_id"] == "node-telemetry-01"

            ping_fail = await client.post(
                "/api/v1/models/ping",
                json={
                    "model": {
                        "provider": "OPENAI",
                        "model_name": "bad-model",
                        "base_url": "http://127.0.0.1:1/v1",
                    },
                },
            )
            assert ping_fail.status_code == 200
            assert ping_fail.json()["reachable"] is False
            assert ping_fail.json()["error"]

            # 2. Agent 运行完成帧携带 duration_ms / tool_call_count / estimated_tokens / engine_node_id
            agent_resp = await client.post(
                "/api/v1/agent/chat/stream",
                json={
                    "agent_code": "telemetry-agent",
                    "session_id": "sess-tele-1",
                    "user_id": "u1",
                    "query": "[RUN_PYTHON: from pathlib import Path; Path('metrics.csv').write_text('day,qps\\nMon,120\\n'); print('done')]",
                    "enable_sandbox": True,
                    "enable_long_term_memory": False,
                    "model": {"provider": "MOCK", "model_name": "mock-chat", "base_url": "mock://local"},
                },
            )
            events = [
                json.loads(line.removeprefix("data:").strip())
                for line in agent_resp.text.splitlines()
                if line.startswith("data:")
            ]
            finished_evt = next(e for e in events if e["event_type"] == "RUN_FINISHED")
            payload = finished_evt["payload"]
            assert payload["duration_ms"] >= 1
            assert payload["tool_call_count"] == 1
            assert payload["estimated_tokens"] >= 1
            assert payload["engine_node_id"] == "node-telemetry-01"

            # 3. 沙箱 CSV 文件在线预览、ZIP 二进制预览识别及越界 403 拦截
            csv_prev = await client.get(
                "/api/v1/sandbox/preview",
                params={
                    "agent_code": "telemetry-agent",
                    "user_id": "u1",
                    "session_id": "sess-tele-1",
                    "file_path": "metrics.csv",
                },
            )
            assert csv_prev.status_code == 200
            csv_body = csv_prev.json()
            assert csv_body["preview_kind"] == "csv"
            assert "day,qps" in csv_body["content"]

            zip_buf = io.BytesIO()
            with zipfile.ZipFile(zip_buf, "w") as zf:
                zf.writestr("a.txt", "binary archive")
            await client.post(
                "/api/v1/sandbox/upload",
                data={"agent_code": "telemetry-agent", "user_id": "u1", "session_id": "sess-tele-1"},
                files={"file": ("bundle.zip", zip_buf.getvalue(), "application/zip")},
            )
            bin_prev = await client.get(
                "/api/v1/sandbox/preview",
                params={
                    "agent_code": "telemetry-agent",
                    "user_id": "u1",
                    "session_id": "sess-tele-1",
                    "file_path": "bundle.zip",
                },
            )
            assert bin_prev.status_code == 200
            assert bin_prev.json()["preview_kind"] == "binary"

            escape_prev = await client.get(
                "/api/v1/sandbox/preview",
                params={
                    "agent_code": "telemetry-agent",
                    "user_id": "u1",
                    "session_id": "sess-tele-1",
                    "file_path": "../../etc/passwd",
                },
            )
            assert escape_prev.status_code == 403

            # 4. Workflow 运行节点与结束帧均携带耗时指标
            wf_resp = await client.post(
                "/api/v1/workflow/run/stream",
                json={
                    "session_id": "wf-tele-1",
                    "user_id": "u1",
                    "inputs": {"query": "test"},
                    "default_model": {"provider": "MOCK", "model_name": "mock-chat", "base_url": "mock://local"},
                    "workflow": {
                        "workflow_code": "tele_flow",
                        "name": "遥测工作流",
                        "nodes": [
                            {"node_id": "start", "node_type": "start"},
                            {
                                "node_id": "code1",
                                "node_type": "code_sandbox",
                                "python_code": "print('wf_sandbox_ok')",
                                "output_key": "code_out",
                            },
                            {"node_id": "end", "node_type": "end", "answer_template": "结果:{code_out}"},
                        ],
                        "edges": [
                            {"source_node_id": "start", "target_node_id": "code1"},
                            {"source_node_id": "code1", "target_node_id": "end"},
                        ],
                    },
                },
            )
            wf_events = [
                json.loads(line.removeprefix("data:").strip())
                for line in wf_resp.text.splitlines()
                if line.startswith("data:")
            ]
            node_fin = next(e for e in wf_events if e["event_type"] == "NODE_FINISHED")
            assert node_fin["payload"]["duration_ms"] >= 1
            wf_fin = next(e for e in wf_events if e["event_type"] == "RUN_FINISHED")
            assert wf_fin["payload"]["duration_ms"] >= 1
            assert wf_fin["payload"]["tool_call_count"] == 1


async def test_lightrag_graph_snapshot_export(tmp_path: Path) -> None:
    """验证 LightRAG 知识库入库后可正确解析 GraphML 导出实体节点与关系连线快照。"""
    settings = EngineSettings(
        node_id="node-graph-01",
        database_url=f"sqlite+aiosqlite:///{tmp_path / 'state.db'}",
        shared_storage_root=str(tmp_path / "shared"),
        sandbox_mode="local_sticky",
    )
    app = create_app(settings)

    async with app.router.lifespan_context(app):
        transport = ASGITransport(app=app)
        async with AsyncClient(transport=transport, base_url="http://test") as client:
            # 未建库前返回空图谱但不报错
            empty_res = await client.get(
                "/api/v1/lightrag/graph",
                params={"space_id": "default", "kb_code": "arch-kb"},
            )
            assert empty_res.status_code == 200
            assert empty_res.json()["total_nodes"] == 0

            # 入库一篇文档后导出图谱拓扑
            ins_res = await client.post(
                "/api/v1/lightrag/insert",
                json={
                    "space_id": "default",
                    "kb_code": "arch-kb",
                    "title": "集群架构说明",
                    "content": "Nginx网关通过一致性哈希转发请求到LangGraph无状态引擎，引擎将会话记忆写入PostgreSQL数据库和Redis流总线。",
                },
            )
            assert ins_res.status_code == 200

            graph_res = await client.get(
                "/api/v1/lightrag/graph",
                params={"space_id": "default", "kb_code": "arch-kb", "max_nodes": 50},
            )
            assert graph_res.status_code == 200
            snap = graph_res.json()
            assert snap["total_nodes"] >= 2
            assert len(snap["nodes"]) >= 2
            assert len(snap["edges"]) >= 1
            assert snap["nodes"][0]["degree"] >= 1
