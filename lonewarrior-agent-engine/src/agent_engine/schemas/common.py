"""基础模型配置、消息与统一 SSE 流式事件契约。"""

from typing import Any

from pydantic import BaseModel, Field


class LlmModelConfig(BaseModel):
    """单次请求由管理平台下发的无状态 LLM 连接配置（引擎节点本地不保存密钥）。"""

    provider: str = Field(default="openai_compatible", min_length=1)
    model_name: str = Field(min_length=1)
    base_url: str = Field(min_length=1, description="OpenAI 兼容接口根地址，支持 mock://local 用于离线联调测试")
    api_key: str = Field(default="")
    temperature: float = Field(default=0.3, ge=0.0, le=2.0)
    max_tokens: int = Field(default=4096, ge=64, le=131072)


class ModelPingRequest(BaseModel):
    """大模型连通性与首包往返延迟探活请求体。"""

    model: LlmModelConfig
    prompt: str = Field(default="Reply with the single word PONG.", min_length=1)


class ModelPingResult(BaseModel):
    """大模型连通性探活结果。"""

    reachable: bool
    model_name: str
    latency_ms: int = Field(ge=0)
    reply_preview: str = Field(default="")
    error: str | None = Field(default=None)
    node_id: str


class ToolCallSpec(BaseModel):
    """大模型输出的单次工具调用声明。"""

    call_id: str = Field(min_length=1)
    tool_name: str = Field(min_length=1)
    arguments: dict[str, Any] = Field(default_factory=dict)
    extra_content: dict[str, Any] | None = Field(
        default=None,
        description="兼容 Gemini 3 thought_signature 等厂商扩展元数据，多轮回传时原样携带",
    )


class ChatMessage(BaseModel):
    """标准化的多轮对话消息。"""

    role: str = Field(min_length=1, description="system / user / assistant / tool")
    content: str = Field(default="")
    reasoning_content: str | None = Field(default=None)
    tool_calls: list[ToolCallSpec] = Field(default_factory=list)
    tool_call_id: str | None = Field(default=None)
    name: str | None = Field(default=None)


class StreamChunk(BaseModel):
    """统一 SSE 事件帧（同时服务于 Agent 流式对话与 DAG 工作流流式执行）。

    event_type 枚举约定：
    - RUN_STARTED: 运行开始
    - MEMORY_RETRIEVED: 命中外部长期记忆（语义 + 图谱）
    - THINKING_DELTA: 思考过程增量文本
    - TEXT_DELTA: 最终回复增量文本
    - TOOL_CALL_START: 开始调用工具
    - TOOL_CALL_RESULT: 工具执行返回
    - APPROVAL_REQUIRED: 触发高危操作人工审批，图状态已持久化挂起
    - FILE_ARTIFACT: 沙箱生成了可供下载的文件产物
    - NODE_STARTED: 工作流节点开始执行
    - NODE_FINISHED: 工作流节点执行完成
    - RUN_FINISHED: 整次运行完成
    - RUN_ERROR: 运行异常终止
    """

    event_type: str = Field(min_length=1)
    run_id: str = Field(min_length=1)
    session_id: str = Field(min_length=1)
    node_id: str = Field(description="处理本次事件的 Python 引擎实例 ID")
    sequence: int = Field(default=0, ge=0)
    delta: str | None = Field(default=None)
    tool_name: str | None = Field(default=None)
    tool_call_id: str | None = Field(default=None)
    workflow_node_id: str | None = Field(default=None)
    payload: dict[str, Any] = Field(default_factory=dict)

    def to_sse_line(self) -> str:
        """序列化为标准 Server-Sent Events 帧格式。"""
        json_text = self.model_dump_json()
        return f"event: {self.event_type}\ndata: {json_text}\n\n"
