"""自主 Agent 运行请求、审批恢复与 LangGraph 图状态实体定义。"""

from typing import Any

from pydantic import BaseModel, Field

from agent_engine.schemas.common import ChatMessage, LlmModelConfig, ToolCallSpec
from agent_engine.schemas.plugin import ApiToolDefinition, McpServerConfig, SkillReference


class SubAgentConfig(BaseModel):
    """主从多智能体协同中的子智能体定义。"""

    agent_code: str = Field(min_length=1)
    name: str = Field(min_length=1)
    description: str = Field(min_length=1)
    system_prompt: str = Field(default="你是一个专注完成特定子任务的专业助手。")
    model: LlmModelConfig
    api_tools: list[ApiToolDefinition] = Field(default_factory=list)


class KnowledgeSnippet(BaseModel):
    """由管理平台或知识库预检索注入的知识片段。"""

    source: str = Field(default="knowledge_base")
    content: str = Field(min_length=1)
    score: float = Field(default=1.0)


class AgentChatRequest(BaseModel):
    """Agent 流式对话请求体（完全自包含配置，使 Python 节点保持无状态）。"""

    run_id: str | None = Field(default=None)
    space_id: str = Field(default="default")
    agent_code: str = Field(min_length=1)
    session_id: str = Field(min_length=1)
    user_id: str = Field(min_length=1)
    query: str = Field(min_length=1)

    system_prompt: str = Field(default="你是一个高效、严谨的企业级 AI 智能助手。")
    model: LlmModelConfig
    max_iterations: int = Field(default=8, ge=1, le=25)

    enable_sandbox: bool = Field(default=True, description="是否开启沙箱代码执行与文件工作区能力")
    enable_long_term_memory: bool = Field(default=True, description="是否开启跨会话长期记忆检索与自动沉淀")
    require_sandbox_approval: bool = Field(default=False, description="沙箱写/执行代码前是否需要人工审批")

    uploaded_files: list[str] = Field(default_factory=list, description="本次对话关联的用户已上传沙箱文件名列表")
    variables: dict[str, Any] = Field(default_factory=dict)
    kb_codes: list[str] = Field(default_factory=list, description="绑定的 LightRAG 知识库编码列表")
    lightrag_mode: str = Field(default="hybrid", description="默认 LightRAG 检索模式")
    knowledge_snippets: list[KnowledgeSnippet] = Field(default_factory=list)

    api_tools: list[ApiToolDefinition] = Field(default_factory=list)
    mcp_servers: list[McpServerConfig] = Field(default_factory=list)
    skills: list[SkillReference] = Field(default_factory=list)
    sub_agents: list[SubAgentConfig] = Field(default_factory=list)


class StopRunRequest(BaseModel):
    """停止正在执行的 Agent 或工作流任务请求体。"""

    session_id: str = Field(min_length=1)
    run_id: str = Field(min_length=1)


class ApprovalDecisionRequest(BaseModel):
    """人工审批通过或拒绝请求体（支持落到集群任意节点恢复执行）。"""

    session_id: str = Field(min_length=1)
    run_id: str = Field(min_length=1)
    approved: bool
    comment: str = Field(default="")


class PendingApprovalSnapshot(BaseModel):
    """当触发人工审批挂起时，持久化到外部数据库的完整断点快照。"""

    run_id: str = Field(min_length=1)
    session_id: str = Field(min_length=1)
    request: AgentChatRequest
    messages: list[ChatMessage]
    pending_tool_calls: list[ToolCallSpec]
    iteration: int = Field(default=0)
    initial_turn_index: int = Field(
        default=0,
        description="挂起前外部数据库已有历史消息条数，用于恢复完成后精准增量落盘本轮消息",
    )


class AgentGraphState(BaseModel):
    """LangGraph StateGraph 使用的强类型 Pydantic 图状态模型。"""

    run_id: str
    session_id: str
    user_id: str
    space_id: str
    agent_code: str
    messages: list[ChatMessage] = Field(default_factory=list)
    pending_tool_calls: list[ToolCallSpec] = Field(default_factory=list)
    retrieved_memories: list[str] = Field(default_factory=list)
    generated_files: list[str] = Field(default_factory=list)
    iteration: int = Field(default=0)
    max_iterations: int = Field(default=8)
    tool_call_count: int = Field(default=0)
    waiting_approval: bool = Field(default=False)
    stopped: bool = Field(default=False)
    final_answer: str = Field(default="")
