"""端到端验证 FastAPI + LangGraph Agent 流式对话、跨节点人工审批恢复与动态 DAG 工作流编译执行。"""

import json
from pathlib import Path

from httpx import ASGITransport, AsyncClient

from agent_engine.config import EngineSettings
from agent_engine.main import create_app


def _parse_sse_events(raw_text: str) -> list[dict]:
    events: list[dict] = []
    for line in raw_text.splitlines():
        if line.startswith("data: "):
            events.append(json.loads(line.removeprefix("data: ").strip()))
    return events


async def test_agent_sandbox_tool_and_cross_node_approval_resume(tmp_path: Path) -> None:
    shared_db = f"sqlite+aiosqlite:///{tmp_path / 'cluster.db'}"
    shared_storage = str(tmp_path / "shared_vol")

    # 模拟无状态集群中的两个独立节点：node-1 与 node-2（零内存共享，只共享外部 DB 与共享存储卷）
    app_node1 = create_app(
        EngineSettings(
            node_id="engine-node-1",
            database_url=shared_db,
            shared_storage_root=shared_storage,
        )
    )
    app_node2 = create_app(
        EngineSettings(
            node_id="engine-node-2",
            database_url=shared_db,
            shared_storage_root=shared_storage,
        )
    )

    async with app_node1.router.lifespan_context(app_node1), app_node2.router.lifespan_context(app_node2):
        async with (
            AsyncClient(transport=ASGITransport(app=app_node1), base_url="http://node1") as client1,
            AsyncClient(transport=ASGITransport(app=app_node2), base_url="http://node2") as client2,
        ):
            # 1. 在 node-1 发起带高危沙箱审批的请求 -> 期望触发 APPROVAL_REQUIRED 挂起并落盘外部 DB
            chat_req = {
                "run_id": "run_approval_001",
                "space_id": "sp_prod",
                "agent_code": "data_analyst",
                "session_id": "sess_ha_01",
                "user_id": "u_admin",
                "query": "[RUN_PYTHON: from pathlib import Path; Path('result.csv').write_text('ok,123'); print('DONE_123')]",
                "model": {"model_name": "mock-model", "base_url": "mock://local"},
                "enable_sandbox": True,
                "require_sandbox_approval": True,
                "enable_long_term_memory": True,
            }
            resp1 = await client1.post("/api/v1/agent/chat/stream", json=chat_req)
            assert resp1.status_code == 200
            assert resp1.headers["X-Engine-Node"] == "engine-node-1"

            events1 = _parse_sse_events(resp1.text)
            event_types1 = [e["event_type"] for e in events1]
            assert "RUN_STARTED" in event_types1
            assert "APPROVAL_REQUIRED" in event_types1
            assert "RUN_FINISHED" not in event_types1

            # 2. 在完全独立的 node-2 提交“审批通过” -> 验证从外部 DB 无缝弹出快照续跑沙箱并产出文件产物！
            approval_req = {
                "session_id": "sess_ha_01",
                "run_id": "run_approval_001",
                "approved": True,
                "comment": "允许在隔离沙箱生成报表",
            }
            resp2 = await client2.post("/api/v1/runtime/approval", json=approval_req)
            assert resp2.status_code == 200
            assert resp2.headers["X-Engine-Node"] == "engine-node-2"

            events2 = _parse_sse_events(resp2.text)
            event_types2 = [e["event_type"] for e in events2]
            assert "TOOL_CALL_START" in event_types2
            assert "FILE_ARTIFACT" in event_types2
            assert "TOOL_CALL_RESULT" in event_types2
            assert "RUN_FINISHED" in event_types2

            # 3. 从 node-2 安全下载沙箱刚生成的 result.csv
            dl_resp = await client2.post(
                "/api/v1/sandbox/download",
                json={
                    "agent_code": "data_analyst",
                    "user_id": "u_admin",
                    "session_id": "sess_ha_01",
                    "file_path": "/workspace/result.csv",
                },
            )
            assert dl_resp.status_code == 200
            assert dl_resp.text == "ok,123"

            # 4. 发起第二轮对话（落回 node-1），验证自动命中刚才沉淀到外部数据库的长期记忆
            round2_resp = await client1.post(
                "/api/v1/agent/chat/stream",
                json={
                    "space_id": "sp_prod",
                    "agent_code": "data_analyst",
                    "session_id": "sess_ha_02",
                    "user_id": "u_admin",
                    "query": "刚才生成的 result.csv 结果是什么？",
                    "model": {"model_name": "mock-model", "base_url": "mock://local"},
                    "enable_long_term_memory": True,
                },
            )
            events_round2 = _parse_sse_events(round2_resp.text)
            assert any(e["event_type"] == "MEMORY_RETRIEVED" for e in events_round2)


async def test_dynamic_dag_workflow_execution(tmp_path: Path) -> None:
    app = create_app(
        EngineSettings(
            node_id="wf-node-1",
            database_url=f"sqlite+aiosqlite:///{tmp_path / 'wf.db'}",
            shared_storage_root=str(tmp_path / "wf_shared"),
        )
    )

    workflow_payload = {
        "session_id": "wf_sess_01",
        "user_id": "u_dev",
        "inputs": {"score": 92},
        "default_model": {"model_name": "mock-model", "base_url": "mock://local"},
        "workflow": {
            "workflow_code": "credit_eval_flow",
            "name": "风控评分动态分支工作流",
            "nodes": [
                {"node_id": "n_start", "node_type": "start", "label": "开始"},
                {
                    "node_id": "n_calc",
                    "node_type": "code_sandbox",
                    "label": "沙箱计算评级",
                    "output_key": "tier",
                    "python_code": (
                        "import os, json\n"
                        "ctx = json.loads(os.environ['WORKFLOW_CONTEXT_JSON'])\n"
                        "print('VIP' if int(ctx['score']) >= 80 else 'NORMAL')\n"
                    ),
                },
                {
                    "node_id": "n_cond",
                    "node_type": "condition",
                    "label": "判断客户等级",
                    "branches": [
                        {
                            "branch_id": "b_vip",
                            "variable_key": "tier",
                            "operator": "equals",
                            "expected_value": "VIP",
                            "target_node_id": "n_vip_llm",
                        }
                    ],
                    "default_target_node_id": "n_normal_end",
                },
                {
                    "node_id": "n_vip_llm",
                    "node_type": "llm",
                    "label": "生成 VIP 专属方案",
                    "prompt_template": "请为评分为 {score} 的 {tier} 客户生成授信意见",
                    "output_key": "advice",
                },
                {
                    "node_id": "n_vip_end",
                    "node_type": "end",
                    "label": "VIP 结束",
                    "answer_template": "等级={tier} | 意见={advice}",
                },
                {
                    "node_id": "n_normal_end",
                    "node_type": "end",
                    "label": "普通结束",
                    "answer_template": "普通客户等级={tier}",
                },
            ],
            "edges": [
                {"source_node_id": "n_start", "target_node_id": "n_calc"},
                {"source_node_id": "n_calc", "target_node_id": "n_cond"},
                {"source_node_id": "n_cond", "target_node_id": "n_vip_llm"},
                {"source_node_id": "n_cond", "target_node_id": "n_normal_end"},
                {"source_node_id": "n_vip_llm", "target_node_id": "n_vip_end"},
            ],
        },
    }

    async with app.router.lifespan_context(app):
        async with AsyncClient(transport=ASGITransport(app=app), base_url="http://wf") as client:
            resp = await client.post("/api/v1/workflow/run/stream", json=workflow_payload)
            assert resp.status_code == 200
            events = _parse_sse_events(resp.text)
            finish_events = [e for e in events if e["event_type"] == "RUN_FINISHED"]
            assert len(finish_events) == 1
            payload = finish_events[0]["payload"]
            assert payload["executed_nodes"] == ["n_start", "n_calc", "n_cond", "n_vip_llm", "n_vip_end"]
            assert "等级=VIP" in payload["final_output"]
