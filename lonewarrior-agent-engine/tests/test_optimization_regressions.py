"""覆盖本次深度排查修复的回归单测：驼峰参数兼容、沙箱并发隔离、Skill ZIP 安全校验、审批第1轮落盘与会话管理。"""

import asyncio
import io
import json
import zipfile
from pathlib import Path

import pytest
from httpx import ASGITransport, AsyncClient

from agent_engine.config import EngineSettings
from agent_engine.http_utils import should_bypass_system_proxy
from agent_engine.llm.openai_client import _to_wire_message
from agent_engine.main import create_app
from agent_engine.plugins.api_executor import build_api_request
from agent_engine.sandbox.sandbox_manager import SandboxAccessDeniedError, SandboxManager
from agent_engine.schemas.common import ChatMessage, ToolCallSpec
from agent_engine.schemas.plugin import ApiToolDefinition
from agent_engine.storage.redis_bus import DistributedStreamBus


def test_api_param_mapping_accepts_camel_case_adp_spec() -> None:
    """验证 ApiParamMapping 同时兼容原 ADP api_spec.json 的驼峰字段名。"""
    tool = ApiToolDefinition.model_validate(
        {
            "name": "nested_schema_demo",
            "description": "兼容驼峰契约测试",
            "api_url": "http://127.0.0.1:18080/api/demo/{tenantId}",
            "request_type": "POST",
            "api_params": [
                {
                    "paramName": "X-Trace-Enabled",
                    "paramPosition": "header",
                    "assignMethod": "quote",
                    "paramValue": "traceEnabled",
                },
                {
                    "paramName": "tenantId",
                    "paramPosition": "path",
                    "assignMethod": "quote",
                    "paramValue": "tenantId",
                },
                {
                    "paramName": "page",
                    "paramPosition": "query",
                    "assignMethod": "quote",
                    "paramValue": "page",
                },
                {
                    "paramName": "request",
                    "paramPosition": "body",
                    "assignMethod": "quote",
                    "paramValue": "request",
                },
            ],
        }
    )
    built = build_api_request(
        tool,
        {
            "tenantId": "t-01",
            "traceEnabled": True,
            "page": 2,
            "request": {"orderNo": "ORD-999"},
        },
    )
    assert built.url == "http://127.0.0.1:18080/api/demo/t-01"
    assert built.headers["X-Trace-Enabled"] == "true"
    assert built.query_params == {"page": 2}
    assert built.json_body == {"orderNo": "ORD-999"}


async def test_sandbox_concurrent_scripts_do_not_collide(tmp_path: Path) -> None:
    """验证同一会话并发执行多个沙箱脚本时使用独立临时脚本文件，不会互相覆盖且不污染产物列表。"""
    settings = EngineSettings(
        node_id="node-conc",
        database_url=f"sqlite+aiosqlite:///{tmp_path / 'state.db'}",
        shared_storage_root=str(tmp_path / "shared"),
        sandbox_mode="local_sticky",
    )
    manager = SandboxManager(settings)

    # 并发启动三个独立 Python 沙箱任务，各自 sleep 错开结束时机并输出专属标识与产物文件。
    tasks = [
        manager.execute_python(
            agent_code="ops-agent",
            user_id="u1",
            session_id="sess-concurrent",
            code=(
                f"import time; from pathlib import Path; time.sleep({0.05 * (3 - idx)}); "
                f"Path('out_{idx}.txt').write_text('ok_{idx}'); print('JOB_{idx}')"
            ),
        )
        for idx in range(3)
    ]
    results = await asyncio.gather(*tasks)

    for idx, res in enumerate(results):
        assert res.exit_code == 0, res.stderr
        assert f"JOB_{idx}" in res.stdout
        artifact_names = [f.file_name for f in res.created_files]
        assert not any(name.startswith("_runner_") for name in artifact_names)

    listed_names = [f.file_name for f in manager.list_workspace_files("ops-agent", "u1", "sess-concurrent")]
    assert sorted(listed_names) == ["out_0.txt", "out_1.txt", "out_2.txt"]


async def test_skill_zip_upload_and_zip_slip_blocked(tmp_path: Path) -> None:
    """验证 Skill ZIP 安全解压物化、目录树提取及 Zip Slip 恶意路径拦截。"""
    settings = EngineSettings(
        node_id="node-skill",
        database_url=f"sqlite+aiosqlite:///{tmp_path / 'state.db'}",
        shared_storage_root=str(tmp_path / "shared"),
        sandbox_mode="local_sticky",
    )
    app = create_app(settings)

    good_buf = io.BytesIO()
    with zipfile.ZipFile(good_buf, "w") as zf:
        zf.writestr("demo-skill/SKILL.md", "# 演示技能\n允许沙箱只读读取。")
        zf.writestr("demo-skill/scripts/run.py", "print('hello')")
    good_buf.seek(0)

    evil_buf = io.BytesIO()
    with zipfile.ZipFile(evil_buf, "w") as zf:
        zf.writestr("../escape.txt", "malicious")
    evil_buf.seek(0)

    async with app.router.lifespan_context(app):
        transport = ASGITransport(app=app)
        async with AsyncClient(transport=transport, base_url="http://test") as client:
            ok_resp = await client.post(
                "/api/v1/skills/upload-zip",
                data={"skill_code": "demo-skill"},
                files={"file": ("demo-skill.zip", good_buf.getvalue(), "application/zip")},
            )
            assert ok_resp.status_code == 200
            body = ok_resp.json()
            assert "# 演示技能" in body["skill_markdown"]
            assert body["file_tree"] == ["demo-skill/SKILL.md", "demo-skill/scripts/run.py"]

            # 验证 Zip Slip 被 403 拦截
            bad_resp = await client.post(
                "/api/v1/skills/upload-zip",
                data={"skill_code": "evil-skill"},
                files={"file": ("evil.zip", evil_buf.getvalue(), "application/zip")},
            )
            assert bad_resp.status_code == 403

            # 同步验证纯文本 SKILL.md 物化
            sync_resp = await client.post(
                "/api/v1/skills/sync-md",
                json={"skill_code": "text-skill", "skill_markdown": "# 文本技能"},
            )
            assert sync_resp.status_code == 200
            assert (tmp_path / "shared" / "skills" / "text-skill" / "SKILL.md").read_text(encoding="utf-8") == "# 文本技能"

    with pytest.raises(SandboxAccessDeniedError):
        await SandboxManager(settings).extract_skill_zip("bad", evil_buf.getvalue())


async def test_first_turn_approval_reject_and_approve_persist_history_and_delete(tmp_path: Path) -> None:
    """验证第 1 轮高危操作审批拒绝与批准后会话历史完整落盘（不漏 user 消息、不重入）及删除清理。"""
    settings = EngineSettings(
        node_id="node-approval",
        database_url=f"sqlite+aiosqlite:///{tmp_path / 'state.db'}",
        shared_storage_root=str(tmp_path / "shared"),
        sandbox_mode="local_sticky",
    )
    app = create_app(settings)

    async with app.router.lifespan_context(app):
        transport = ASGITransport(app=app)
        async with AsyncClient(transport=transport, base_url="http://test") as client:
            # 场景 A：第 1 轮触发审批 -> 拒绝执行 -> 必须保留 user + assistant(tool_call) + tool(rejected) + assistant(final)
            start_resp = await client.post(
                "/api/v1/agent/chat/stream",
                json={
                    "agent_code": "guard-agent",
                    "session_id": "sess-reject-1",
                    "user_id": "u1",
                    "query": "[RUN_PYTHON: print('danger')]",
                    "enable_sandbox": True,
                    "require_sandbox_approval": True,
                    "enable_long_term_memory": False,
                    "model": {"provider": "MOCK", "model_name": "mock", "base_url": "mock://local"},
                },
            )
            events = [
                json.loads(line.removeprefix("data:").strip())
                for line in start_resp.text.splitlines()
                if line.startswith("data:")
            ]
            approval_evt = next(e for e in events if e["event_type"] == "APPROVAL_REQUIRED")
            run_id = approval_evt["run_id"]

            reject_resp = await client.post(
                "/api/v1/runtime/approval",
                json={"session_id": "sess-reject-1", "run_id": run_id, "approved": False, "comment": "禁止执行"},
            )
            reject_events = [
                json.loads(line.removeprefix("data:").strip())
                for line in reject_resp.text.splitlines()
                if line.startswith("data:")
            ]
            assert any(e["event_type"] == "RUN_FINISHED" for e in reject_events)

            hist_resp = await client.get("/api/v1/sessions/sess-reject-1/messages")
            assert hist_resp.status_code == 200
            msgs = hist_resp.json()
            roles = [m["role"] for m in msgs]
            assert roles == ["user", "assistant", "tool", "assistant"]
            assert "用户拒绝了执行工具" in msgs[2]["content"]

            # 验证删除清理接口
            del_resp = await client.delete("/api/v1/sessions/sess-reject-1")
            assert del_resp.status_code == 200
            assert del_resp.json()["deleted_messages"] == 4

            hist_after_del = await client.get("/api/v1/sessions/sess-reject-1/messages")
            assert hist_after_del.json() == []

            # 场景 B：第 1 轮触发审批 -> 批准执行 -> 同样必须完整落盘 user + assistant + tool + assistant 四条记录
            start_ok = await client.post(
                "/api/v1/agent/chat/stream",
                json={
                    "agent_code": "guard-agent",
                    "session_id": "sess-approve-1",
                    "user_id": "u1",
                    "query": "[RUN_PYTHON: print('safe_ok')]",
                    "enable_sandbox": True,
                    "require_sandbox_approval": True,
                    "enable_long_term_memory": False,
                    "model": {"provider": "MOCK", "model_name": "mock", "base_url": "mock://local"},
                },
            )
            ok_events = [
                json.loads(line.removeprefix("data:").strip())
                for line in start_ok.text.splitlines()
                if line.startswith("data:")
            ]
            ok_run_id = next(e["run_id"] for e in ok_events if e["event_type"] == "APPROVAL_REQUIRED")
            await client.post(
                "/api/v1/runtime/approval",
                json={"session_id": "sess-approve-1", "run_id": ok_run_id, "approved": True, "comment": "批准"},
            )
            ok_hist = (await client.get("/api/v1/sessions/sess-approve-1/messages")).json()
            assert [m["role"] for m in ok_hist] == ["user", "assistant", "tool", "assistant"]
            assert "safe_ok" in ok_hist[2]["content"]


async def test_stream_bus_reconnect_idle_timeout() -> None:
    """验证未发送终止帧时重连订阅在达到 max_idle_seconds 后会主动输出 RUN_ERROR 并释放连接。"""
    bus = DistributedStreamBus(redis_url=None)
    received = []
    async for chunk in bus.replay_and_subscribe(run_id="run_hanging", after_sequence=-1, max_idle_seconds=0.15):
        received.append(chunk)
    assert len(received) == 1
    assert received[0].event_type == "RUN_ERROR"


def test_should_bypass_system_proxy_for_local_and_private_hosts() -> None:
    """验证本地环回、私有网段与容器内部主机名均自动绕过宿主机系统代理，公网域名保持原状。"""
    assert should_bypass_system_proxy("http://127.0.0.1:8001/api/v1/health") is True
    assert should_bypass_system_proxy("http://localhost:11434/v1") is True
    assert should_bypass_system_proxy("http://192.168.1.50:8080/mcp") is True
    assert should_bypass_system_proxy("http://nginx-gateway:18000/api/v1/health") is True
    assert should_bypass_system_proxy("https://dashscope.aliyuncs.com/compatible-mode/v1") is False


def test_wire_message_preserves_gemini_thought_signature() -> None:
    """验证多轮工具调用序列化为 OpenAI wire 格式时完整保留 Gemini 3 extra_content.google.thought_signature。"""
    msg = ChatMessage(
        role="assistant",
        content="",
        tool_calls=[
            ToolCallSpec(
                call_id="call_g3",
                tool_name="get_weather",
                arguments={"city": "北京"},
                extra_content={"google": {"thought_signature": "sig_abc123"}},
            )
        ],
    )
    wire = _to_wire_message(msg)
    assert wire["tool_calls"][0]["extra_content"] == {"google": {"thought_signature": "sig_abc123"}}
