"""外部 HTTP API 工具动态参数映射与鉴权执行器（完整兼容 ADP api_spec.json 协议）。"""

import json
from typing import Any
from urllib.parse import quote

import httpx

from pydantic import BaseModel, Field

from agent_engine.http_utils import create_async_http_client
from agent_engine.sandbox.sandbox_manager import SandboxManager
from agent_engine.schemas.plugin import ApiParamMapping, ApiToolDefinition, PluginAuthConfig


class BuiltApiRequest(BaseModel):
    """经过 api_params 映射解析后的最终 HTTP 请求参数包。"""

    method: str
    url: str
    headers: dict[str, str] = Field(default_factory=dict)
    query_params: dict[str, Any] = Field(default_factory=dict)
    json_body: Any = Field(default=None)


def build_api_request(
    tool: ApiToolDefinition,
    arguments: dict[str, Any],
    sandbox_context: tuple[SandboxManager, str, str, str] | None = None,
) -> BuiltApiRequest:
    """按 header / path / query / body 映射规则将模型入参组装为 HTTP 请求。"""
    url = tool.api_url
    headers: dict[str, str] = {}
    query_params: dict[str, Any] = {}
    body_fields: dict[str, Any] = {}
    direct_body: Any = None

    _apply_auth_headers(tool.auth_config, headers)

    # 若工具未显式配置 api_params，按 HTTP 方法采取直观默认映射
    if not tool.api_params:
        method = tool.request_type.upper()
        if method in {"GET", "DELETE"}:
            return BuiltApiRequest(method=method, url=url, headers=headers, query_params=arguments)
        return BuiltApiRequest(method=method, url=url, headers=headers, json_body=arguments)

    single_body_quotes: list[tuple[str, Any]] = []
    for mapping in tool.api_params:
        val = _resolve_param_value(mapping, arguments, sandbox_context)
        if val is None:
            continue

        pos = mapping.param_position.lower()
        if pos == "path":
            placeholder = "{" + mapping.param_name + "}"
            url = url.replace(placeholder, quote(str(val), safe=""))
        elif pos == "header":
            headers[mapping.param_name] = str(val).lower() if isinstance(val, bool) else str(val)
        elif pos == "query":
            query_params[mapping.param_name] = val
        elif pos == "body":
            body_fields[mapping.param_name] = val
            if mapping.assign_method == "quote":
                single_body_quotes.append((mapping.param_name, val))

    # 对齐 api_spec.json：若仅引用了单个复杂对象作为整个 JSON Body（如 request -> body），直接展开该对象作为请求体
    if len(body_fields) == 1 and len(single_body_quotes) == 1 and isinstance(single_body_quotes[0][1], dict):
        direct_body = single_body_quotes[0][1]
    elif body_fields:
        direct_body = body_fields

    return BuiltApiRequest(
        method=tool.request_type.upper(),
        url=url,
        headers=headers,
        query_params=query_params,
        json_body=direct_body,
    )


async def execute_api_tool(
    tool: ApiToolDefinition,
    arguments: dict[str, Any],
    sandbox_context: tuple[SandboxManager, str, str, str] | None = None,
) -> str:
    """发起异步 HTTP 调用并返回格式化文本结果。"""
    built = build_api_request(tool, arguments, sandbox_context=sandbox_context)
    timeout = httpx.Timeout(float(tool.timeout_seconds))

    async with create_async_http_client(built.url, timeout=timeout) as client:
        response = await client.request(
            method=built.method,
            url=built.url,
            headers=built.headers,
            params=built.query_params or None,
            json=built.json_body,
        )

    content_type = response.headers.get("content-type", "")
    if "application/json" in content_type:
        try:
            parsed = response.json()
            body_text = json.dumps(parsed, ensure_ascii=False)
        except ValueError:
            body_text = response.text
    else:
        body_text = response.text

    if response.status_code >= 400:
        return f"[HTTP {response.status_code}] 调用工具 {tool.name} 失败: {body_text[:4000]}"
    return body_text[:12000]


def _apply_auth_headers(auth: PluginAuthConfig, headers: dict[str, str]) -> None:
    if not auth.enabled or not auth.secret_value:
        return
    kind = auth.auth_type.upper()
    if kind == "BEARER":
        headers["Authorization"] = f"Bearer {auth.secret_value}"
    elif kind in {"API_KEY", "CUSTOM_HEADER"}:
        headers[auth.header_name] = auth.secret_value


def _resolve_param_value(
    mapping: ApiParamMapping,
    arguments: dict[str, Any],
    sandbox_context: tuple[SandboxManager, str, str, str] | None,
) -> Any:
    if mapping.assign_method == "fixed":
        return mapping.param_value

    key_path = str(mapping.param_value)
    current: Any = arguments
    for part in key_path.split("."):
        if isinstance(current, dict) and part in current:
            current = current[part]
        else:
            return None

    # 复刻沙箱路径自动换算：当工具参数为 archive_path（如上传打包好的 Skill ZIP）时，
    # 将 AI 传入的沙箱视角路径安全换算为宿主机真实白名单路径（越界立即抛异常拦截）。
    if (
        sandbox_context is not None
        and isinstance(current, str)
        and mapping.param_name in {"archive_path", "sandbox_file_path"}
    ):
        sandbox_mgr, agent_code, user_id, session_id = sandbox_context
        real_path = sandbox_mgr.resolve_sandbox_path(
            agent_code=agent_code,
            user_id=user_id,
            session_id=session_id,
            raw_path=current,
            allow_skills_readonly=True,
        )
        return str(real_path)

    return current
