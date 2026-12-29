"""验证 API 插件的 header / path / query / body 参数映射、鉴权注入与沙箱归档路径安全换算。"""

from pathlib import Path

import pytest

from agent_engine.config import EngineSettings
from agent_engine.plugins.api_executor import build_api_request
from agent_engine.sandbox.sandbox_manager import SandboxAccessDeniedError, SandboxManager
from agent_engine.schemas.plugin import ApiParamMapping, ApiToolDefinition, PluginAuthConfig


def test_complex_nested_api_param_mapping() -> None:
    tool = ApiToolDefinition(
        name="nested_order_api",
        description="复杂嵌套参数映射测试",
        api_url="http://127.0.0.1:18080/api/demo/{tenantId}",
        request_type="POST",
        auth_config=PluginAuthConfig(enabled=True, auth_type="BEARER", secret_value="tok_123"),
        api_params=[
            ApiParamMapping(param_name="X-Source", param_position="header", assign_method="fixed", param_value="ADP"),
            ApiParamMapping(param_name="X-Trace", param_position="header", assign_method="quote", param_value="trace"),
            ApiParamMapping(param_name="tenantId", param_position="path", assign_method="quote", param_value="tenantId"),
            ApiParamMapping(param_name="page", param_position="query", assign_method="quote", param_value="page"),
            ApiParamMapping(param_name="request", param_position="body", assign_method="quote", param_value="request"),
        ],
    )
    arguments = {
        "tenantId": "bank-01",
        "trace": True,
        "page": 2,
        "request": {
            "user": {"id": "u1", "name": "张三"},
            "orders": [{"orderNo": "ORD-99"}],
        },
    }

    built = build_api_request(tool, arguments)
    assert built.url == "http://127.0.0.1:18080/api/demo/bank-01"
    assert built.headers["Authorization"] == "Bearer tok_123"
    assert built.headers["X-Source"] == "ADP"
    assert built.headers["X-Trace"] == "true"
    assert built.query_params == {"page": 2}
    assert built.json_body == {"user": {"id": "u1", "name": "张三"}, "orders": [{"orderNo": "ORD-99"}]}


async def test_archive_path_sandbox_translation_and_guard(tmp_path: Path) -> None:
    settings = EngineSettings(
        node_id="n1",
        database_url=f"sqlite+aiosqlite:///{tmp_path / 't.db'}",
        shared_storage_root=str(tmp_path / "shared"),
    )
    mgr = SandboxManager(settings)
    await mgr.write_text_file("agentA", "u1", "s1", "demo-skill.zip", "fake-zip")

    upload_tool = ApiToolDefinition(
        name="upload_skill_archive",
        description="上传沙箱打包好的技能包",
        api_url="http://127.0.0.1:8080/skills/upload",
        request_type="POST",
        api_params=[
            ApiParamMapping(
                param_name="archive_path",
                param_position="body",
                assign_method="quote",
                param_value="archive_path",
            ),
        ],
    )

    built = build_api_request(
        upload_tool,
        {"archive_path": "/workspace/demo-skill.zip"},
        sandbox_context=(mgr, "agentA", "u1", "s1"),
    )
    assert built.json_body["archive_path"].endswith("demo-skill.zip")
    assert Path(built.json_body["archive_path"]).is_file()

    # 越界路径必须立即拦截
    with pytest.raises(SandboxAccessDeniedError):
        build_api_request(
            upload_tool,
            {"archive_path": "/workspace/../../etc/hosts"},
            sandbox_context=(mgr, "agentA", "u1", "s1"),
        )
