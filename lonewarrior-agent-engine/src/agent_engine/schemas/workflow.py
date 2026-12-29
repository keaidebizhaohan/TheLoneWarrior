"""可视化 DAG 工作流编排 DSL 与 LangGraph 工作流状态实体定义（替代独立 Agent Studio）。"""

from typing import Any

from pydantic import BaseModel, Field

from agent_engine.schemas.common import LlmModelConfig
from agent_engine.schemas.plugin import ApiToolDefinition


class ConditionBranch(BaseModel):
    """条件路由节点中的单条分支规则。"""

    branch_id: str = Field(min_length=1)
    variable_key: str = Field(min_length=1, description="从工作流上下文 context 中读取的变量键")
    operator: str = Field(default="contains", description="equals / not_equals / contains / gt / lt / not_empty")
    expected_value: Any = Field(default=None)
    target_node_id: str = Field(min_length=1)


class WorkflowNode(BaseModel):
    """DAG 工作流单节点定义。

    支持节点类型 (node_type)：
    - start: 入口节点，注入初始输入变量
    - llm: 调用大模型按 prompt_template 渲染并生成输出写入 output_key
    - tool: 调用绑定的 API 工具并将 JSON 结果写入 output_key
    - code_sandbox: 在安全沙箱内运行 Python 脚本处理 context 数据并写入 output_key
    - condition: 按 branches 顺序求值决定下一跳节点
    - knowledge: 从长期记忆与知识库检索相关上下文写入 output_key
    - end: 汇总输出最终结果
    """

    node_id: str = Field(min_length=1)
    node_type: str = Field(min_length=1)
    label: str = Field(default="")
    output_key: str = Field(default="last_output")

    # LLM 节点专用配置
    model: LlmModelConfig | None = Field(default=None)
    system_prompt: str = Field(default="请根据输入数据完成任务。")
    prompt_template: str = Field(default="{input}", description="支持 {var_name} 变量占位符替换")

    # Tool 节点专用配置
    api_tool: ApiToolDefinition | None = Field(default=None)
    tool_arg_mapping: dict[str, str] = Field(
        default_factory=dict,
        description="工具入参名 -> 工作流上下文变量名的映射",
    )

    # Code Sandbox 节点专用配置
    python_code: str = Field(
        default="",
        description="沙箱内执行的 Python 代码，可读取环境变量或 WORKFLOW_INPUT_JSON 并打印结果到 stdout",
    )

    # Condition 条件分支节点专用配置
    branches: list[ConditionBranch] = Field(default_factory=list)
    default_target_node_id: str | None = Field(default=None)

    # Knowledge 节点 LightRAG 检索配置
    kb_code: str | None = Field(default=None, description="可选绑定的 LightRAG 知识库编码")
    lightrag_mode: str = Field(default="hybrid", description="LightRAG 检索模式：naive/local/global/hybrid/mix")

    # End 节点输出模板
    answer_template: str = Field(default="{last_output}")


class WorkflowEdge(BaseModel):
    """DAG 工作流有向边。"""

    source_node_id: str = Field(min_length=1)
    target_node_id: str = Field(min_length=1)


class WorkflowDefinition(BaseModel):
    """完整可视化 DAG 工作流编排图定义（由 Java 管理平台持久化并在运行态下发）。"""

    workflow_code: str = Field(min_length=1)
    name: str = Field(min_length=1)
    nodes: list[WorkflowNode] = Field(min_length=1)
    edges: list[WorkflowEdge] = Field(default_factory=list)


class WorkflowRunRequest(BaseModel):
    """运行 DAG 工作流的无状态请求体。"""

    run_id: str | None = Field(default=None)
    space_id: str = Field(default="default")
    session_id: str = Field(min_length=1)
    user_id: str = Field(min_length=1)
    workflow: WorkflowDefinition
    inputs: dict[str, Any] = Field(default_factory=dict)
    default_model: LlmModelConfig | None = Field(default=None)


class WorkflowGraphState(BaseModel):
    """LangGraph 动态工作流运行时的强类型 Pydantic 图状态模型。"""

    run_id: str
    session_id: str
    user_id: str
    space_id: str
    workflow_code: str
    context: dict[str, Any] = Field(default_factory=dict)
    executed_nodes: list[str] = Field(default_factory=list)
    final_output: str = Field(default="")
    stopped: bool = Field(default=False)
