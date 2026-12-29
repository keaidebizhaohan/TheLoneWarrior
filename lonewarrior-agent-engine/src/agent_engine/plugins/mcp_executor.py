"""远程 MCP Server (HTTP JSON-RPC) 工具发现与调用器。"""

import json
from typing import Any

import httpx
from pydantic import BaseModel, Field

from agent_engine.http_utils import create_async_http_client
from agent_engine.schemas.plugin import McpServerConfig


class McpToolDescriptor(BaseModel):
    """从远程 MCP Server 发现的单个工具描述。"""

    server_code: str
    qualified_name: str
    raw_tool_name: str
    description: str = Field(default="")
    input_schema: dict[str, Any] = Field(default_factory=dict)
    endpoint_url: str
    headers: dict[str, str] = Field(default_factory=dict)
    require_approval: bool = Field(default=False)


async def discover_mcp_tools(server: McpServerConfig) -> list[McpToolDescriptor]:
    """调用远程 MCP Server 的 `tools/list` 发现可用工具。"""
    rpc_payload = {
        "jsonrpc": "2.0",
        "id": "discover-1",
        "method": "tools/list",
        "params": {},
    }
    async with create_async_http_client(server.endpoint_url, timeout=15.0) as client:
        resp = await client.post(server.endpoint_url, headers=server.headers, json=rpc_payload)
        resp.raise_for_status()
        data = resp.json()

    raw_tools = data.get("result", {}).get("tools", [])
    descriptors: list[McpToolDescriptor] = []
    for item in raw_tools:
        raw_name = item["name"]
        descriptors.append(
            McpToolDescriptor(
                server_code=server.server_code,
                qualified_name=f"mcp__{server.server_code}__{raw_name}",
                raw_tool_name=raw_name,
                description=item.get("description", f"MCP 工具 {raw_name}"),
                input_schema=item.get("inputSchema", {"type": "object", "properties": {}}),
                endpoint_url=server.endpoint_url,
                headers=server.headers,
                require_approval=server.require_approval,
            )
        )
    return descriptors


async def call_mcp_tool(descriptor: McpToolDescriptor, arguments: dict[str, Any]) -> str:
    """调用远程 MCP Server 的 `tools/call` 执行具体工具。"""
    rpc_payload = {
        "jsonrpc": "2.0",
        "id": f"call-{descriptor.raw_tool_name}",
        "method": "tools/call",
        "params": {
            "name": descriptor.raw_tool_name,
            "arguments": arguments,
        },
    }
    async with create_async_http_client(descriptor.endpoint_url, timeout=30.0) as client:
        resp = await client.post(descriptor.endpoint_url, headers=descriptor.headers, json=rpc_payload)
        resp.raise_for_status()
        data = resp.json()

    if "error" in data:
        return f"[MCP Error] {json.dumps(data['error'], ensure_ascii=False)}"
    result = data.get("result", {})
    return json.dumps(result, ensure_ascii=False)[:12000]
