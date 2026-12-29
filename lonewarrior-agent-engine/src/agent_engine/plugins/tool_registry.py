"""统一工具注册表：将 API 插件、MCP 工具、沙箱内置工具与子 Agent 委派统一装配为模型工具箱。"""

import json
import logging
from typing import Any

from pydantic import BaseModel, Field

from agent_engine.knowledge.lightrag_service import StatelessLightRagService
from agent_engine.llm.openai_client import OpenAiCompatibleClient
from agent_engine.plugins.api_executor import execute_api_tool
from agent_engine.plugins.mcp_executor import McpToolDescriptor, call_mcp_tool, discover_mcp_tools
from agent_engine.sandbox.sandbox_manager import SandboxManager
from agent_engine.schemas.agent import AgentChatRequest, SubAgentConfig
from agent_engine.schemas.common import ChatMessage
from agent_engine.schemas.lightrag_kb import SUPPORTED_LIGHTRAG_MODES, LightRagQueryRequest
from agent_engine.schemas.plugin import ApiToolDefinition
from agent_engine.schemas.sandbox import SandboxFileInfo

logger = logging.getLogger(__name__)


class ToolMeta(BaseModel):
    """暴露给大模型的单个工具元信息。"""

    name: str
    description: str
    parameters_schema: dict[str, Any] = Field(default_factory=dict)
    require_approval: bool = Field(default=False)
    kind: str = Field(description="api / mcp / sandbox / sub_agent")

    def to_openai_tool(self) -> dict[str, Any]:
        schema = self.parameters_schema or {"type": "object", "properties": {}}
        return {
            "type": "function",
            "function": {
                "name": self.name,
                "description": self.description,
                "parameters": schema,
            },
        }


class ToolExecutionOutcome(BaseModel):
    """单次工具调用的标准化输出（含沙箱新产出的文件列表）。"""

    output_text: str
    created_files: list[SandboxFileInfo] = Field(default_factory=list)


class RuntimeToolset:
    """单次 Agent 运行期间动态构建的工具集合与执行分发器。"""

    def __init__(
        self,
        request: AgentChatRequest,
        sandbox_manager: SandboxManager,
        llm_client: OpenAiCompatibleClient,
        lightrag_service: StatelessLightRagService | None = None,
    ) -> None:
        self._req = request
        self._sandbox = sandbox_manager
        self._llm = llm_client
        self._lightrag = lightrag_service

        self._metas: dict[str, ToolMeta] = {}
        self._api_tools: dict[str, ApiToolDefinition] = {}
        self._mcp_tools: dict[str, McpToolDescriptor] = {}
        self._sub_agents: dict[str, SubAgentConfig] = {}

    @classmethod
    async def build(
        cls,
        request: AgentChatRequest,
        sandbox_manager: SandboxManager,
        llm_client: OpenAiCompatibleClient,
        lightrag_service: StatelessLightRagService | None = None,
    ) -> "RuntimeToolset":
        toolset = cls(request, sandbox_manager, llm_client, lightrag_service)
        toolset._register_api_tools()
        if request.enable_sandbox:
            toolset._register_sandbox_tools()
        if lightrag_service is not None and request.kb_codes:
            toolset._register_lightrag_tool()
        toolset._register_sub_agents()
        await toolset._register_mcp_tools()
        return toolset

    def openai_tools(self) -> list[dict[str, Any]]:
        return [meta.to_openai_tool() for meta in self._metas.values()]

    def requires_approval(self, tool_name: str) -> bool:
        meta = self._metas.get(tool_name)
        if meta is None:
            return False
        return meta.require_approval

    async def execute(self, tool_name: str, arguments: dict[str, Any]) -> ToolExecutionOutcome:
        """按工具类别分发执行。"""
        meta = self._metas.get(tool_name)
        if meta is None:
            return ToolExecutionOutcome(output_text=f"未注册的工具: {tool_name}")

        if meta.kind == "api":
            api_def = self._api_tools[tool_name]
            sandbox_ctx = (self._sandbox, self._req.agent_code, self._req.user_id, self._req.session_id)
            text = await execute_api_tool(api_def, arguments, sandbox_context=sandbox_ctx)
            return ToolExecutionOutcome(output_text=text)

        if meta.kind == "mcp":
            mcp_desc = self._mcp_tools[tool_name]
            text = await call_mcp_tool(mcp_desc, arguments)
            return ToolExecutionOutcome(output_text=text)

        if meta.kind == "sub_agent":
            sub_cfg = self._sub_agents[tool_name]
            task_instruction = str(arguments.get("task", ""))
            text = await self._run_sub_agent(sub_cfg, task_instruction)
            return ToolExecutionOutcome(output_text=text)

        if meta.kind == "lightrag":
            text = await self._execute_lightrag_tool(arguments)
            return ToolExecutionOutcome(output_text=text)

        return await self._execute_sandbox_tool(tool_name, arguments)

    def _register_api_tools(self) -> None:
        for tool in self._req.api_tools:
            schema = tool.input_params_schema or {"type": "object", "properties": {}}
            self._api_tools[tool.name] = tool
            self._metas[tool.name] = ToolMeta(
                name=tool.name,
                description=tool.description,
                parameters_schema=schema,
                require_approval=tool.require_approval,
                kind="api",
            )

    def _register_sandbox_tools(self) -> None:
        need_approval = self._req.require_sandbox_approval

        self._metas["sandbox_execute_python"] = ToolMeta(
            name="sandbox_execute_python",
            description="在当前用户隔离沙箱工作区(/workspace)内执行 Python3 代码，可读取上传文件或生成报表文件。",
            parameters_schema={
                "type": "object",
                "properties": {
                    "code": {"type": "string", "description": "要执行的完整 Python 代码"},
                },
                "required": ["code"],
            },
            require_approval=need_approval,
            kind="sandbox",
        )
        self._metas["sandbox_read_file"] = ToolMeta(
            name="sandbox_read_file",
            description="读取当前用户沙箱(/workspace)或公共技能目录(/skills)下的文本文件内容。",
            parameters_schema={
                "type": "object",
                "properties": {
                    "file_path": {"type": "string", "description": "文件名如 data.csv 或 /workspace/data.csv"},
                },
                "required": ["file_path"],
            },
            require_approval=False,
            kind="sandbox",
        )
        self._metas["sandbox_write_file"] = ToolMeta(
            name="sandbox_write_file",
            description="向当前用户专属沙箱(/workspace)写入或修改文件（如生成报告或编辑 skill.json）。",
            parameters_schema={
                "type": "object",
                "properties": {
                    "file_path": {"type": "string", "description": "相对沙箱路径，如 report.md 或 my-skill/skill.json"},
                    "content": {"type": "string", "description": "完整文本内容"},
                },
                "required": ["file_path", "content"],
            },
            require_approval=need_approval,
            kind="sandbox",
        )
        self._metas["sandbox_pack_skill_zip"] = ToolMeta(
            name="sandbox_pack_skill_zip",
            description="使用内置 zipfile 将沙箱内的技能目录打包为 .zip 归档，便于下载或回传管理平台。",
            parameters_schema={
                "type": "object",
                "properties": {
                    "source_dir": {"type": "string", "description": "待打包目录相对路径"},
                    "zip_name": {"type": "string", "description": "输出 zip 文件名，如 demo-skill.zip"},
                },
                "required": ["source_dir", "zip_name"],
            },
            require_approval=need_approval,
            kind="sandbox",
        )

    def _register_sub_agents(self) -> None:
        for sub in self._req.sub_agents:
            tool_name = f"delegate_to_{sub.agent_code}"
            self._sub_agents[tool_name] = sub
            self._metas[tool_name] = ToolMeta(
                name=tool_name,
                description=f"将专业子任务委派给子智能体【{sub.name}】：{sub.description}",
                parameters_schema={
                    "type": "object",
                    "properties": {
                        "task": {"type": "string", "description": "清晰完整的子任务目标与上下文说明"},
                    },
                    "required": ["task"],
                },
                require_approval=False,
                kind="sub_agent",
            )

    def _register_lightrag_tool(self) -> None:
        bound_kbs = ", ".join(self._req.kb_codes)
        self._metas["lightrag_knowledge_query"] = ToolMeta(
            name="lightrag_knowledge_query",
            description=(
                f"基于 LightRAG 知识图谱与向量分块检索已绑定的专业知识库（{bound_kbs}）。"
                "支持 naive(纯分块)/local(实体细节)/global(全局关系)/hybrid(双路混合)/mix(图谱+向量) 五种模式。"
            ),
            parameters_schema={
                "type": "object",
                "properties": {
                    "query": {"type": "string", "description": "检索问题或核心关键词"},
                    "mode": {
                        "type": "string",
                        "enum": list(SUPPORTED_LIGHTRAG_MODES),
                        "description": "检索模式，默认 hybrid",
                    },
                    "only_need_context": {
                        "type": "boolean",
                        "description": "是否仅返回原始图谱与分块上下文",
                    },
                },
                "required": ["query"],
            },
            require_approval=False,
            kind="lightrag",
        )

    async def _execute_lightrag_tool(self, arguments: dict[str, Any]) -> str:
        if self._lightrag is None:
            return "LightRAG 服务未初始化"
        mode = str(arguments.get("mode") or self._req.lightrag_mode or "hybrid").lower()
        if mode not in SUPPORTED_LIGHTRAG_MODES:
            mode = "hybrid"
        only_ctx = bool(arguments.get("only_need_context", False))
        res = await self._lightrag.query_knowledge(
            LightRagQueryRequest(
                space_id=self._req.space_id,
                kb_codes=self._req.kb_codes,
                query=str(arguments.get("query", "")),
                mode=mode,
                only_need_context=only_ctx,
                model=self._req.model,
            )
        )
        return res.answer

    async def _register_mcp_tools(self) -> None:
        for server in self._req.mcp_servers:
            try:
                discovered = await discover_mcp_tools(server)
                for desc in discovered:
                    self._mcp_tools[desc.qualified_name] = desc
                    self._metas[desc.qualified_name] = ToolMeta(
                        name=desc.qualified_name,
                        description=desc.description,
                        parameters_schema=desc.input_schema,
                        require_approval=desc.require_approval,
                        kind="mcp",
                    )
            except Exception:
                logger.exception("发现远程 MCP Server (%s) 工具失败，已跳过该服务", server.server_code)

    async def _execute_sandbox_tool(self, tool_name: str, arguments: dict[str, Any]) -> ToolExecutionOutcome:
        agent_code = self._req.agent_code
        user_id = self._req.user_id
        session_id = self._req.session_id

        if tool_name == "sandbox_execute_python":
            res = await self._sandbox.execute_python(
                agent_code=agent_code,
                user_id=user_id,
                session_id=session_id,
                code=str(arguments["code"]),
            )
            payload = {
                "exit_code": res.exit_code,
                "stdout": res.stdout,
                "stderr": res.stderr,
                "timed_out": res.timed_out,
                "created_files": [f.sandbox_view_path for f in res.created_files],
            }
            return ToolExecutionOutcome(
                output_text=json.dumps(payload, ensure_ascii=False),
                created_files=res.created_files,
            )

        if tool_name == "sandbox_read_file":
            content = await self._sandbox.read_text_file(
                agent_code=agent_code,
                user_id=user_id,
                session_id=session_id,
                file_path=str(arguments["file_path"]),
            )
            return ToolExecutionOutcome(output_text=content[:12000])

        if tool_name == "sandbox_write_file":
            file_info = await self._sandbox.write_text_file(
                agent_code=agent_code,
                user_id=user_id,
                session_id=session_id,
                file_path=str(arguments["file_path"]),
                content=str(arguments["content"]),
            )
            return ToolExecutionOutcome(
                output_text=f"文件已写入沙箱: {file_info.sandbox_view_path} ({file_info.size_bytes} bytes)",
                created_files=[file_info],
            )

        if tool_name == "sandbox_pack_skill_zip":
            zip_info = await self._sandbox.pack_skill_zip(
                agent_code=agent_code,
                user_id=user_id,
                session_id=session_id,
                source_dir=str(arguments["source_dir"]),
                zip_name=str(arguments["zip_name"]),
            )
            return ToolExecutionOutcome(
                output_text=f"技能归档打包完成: {zip_info.sandbox_view_path}",
                created_files=[zip_info],
            )

        return ToolExecutionOutcome(output_text=f"未知的沙箱工具: {tool_name}")

    async def _run_sub_agent(self, sub_cfg: SubAgentConfig, task_instruction: str) -> str:
        """执行子智能体推理并返回结论给主智能体。"""
        messages = [
            ChatMessage(role="system", content=sub_cfg.system_prompt),
            ChatMessage(role="user", content=task_instruction),
        ]
        reply = await self._llm.complete(model=sub_cfg.model, messages=messages)
        return f"[子智能体 {sub_cfg.name} 回复]\n{reply.content}"
