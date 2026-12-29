"""插件工具（API JSON Schema 参数映射 / MCP / Skill）实体定义。"""

from typing import Any

from pydantic import AliasChoices, BaseModel, ConfigDict, Field


class PluginAuthConfig(BaseModel):
    """API 插件鉴权配置。"""

    enabled: bool = Field(default=False)
    auth_type: str = Field(default="NONE", description="NONE / BEARER / API_KEY / CUSTOM_HEADER")
    header_name: str = Field(default="Authorization")
    secret_value: str = Field(default="")


class ApiParamMapping(BaseModel):
    """API 参数位置映射规则（同时兼容下划线与原 ADP api_spec.json 驼峰协议）。"""

    model_config = ConfigDict(populate_by_name=True)

    param_name: str = Field(
        min_length=1,
        validation_alias=AliasChoices("param_name", "paramName"),
    )
    param_position: str = Field(
        min_length=1,
        description="header / path / query / body",
        validation_alias=AliasChoices("param_position", "paramPosition"),
    )
    assign_method: str = Field(
        default="quote",
        description="fixed（固定常量）或 quote（引用模型入参字段）",
        validation_alias=AliasChoices("assign_method", "assignMethod"),
    )
    param_value: Any = Field(
        default=None,
        validation_alias=AliasChoices("param_value", "paramValue"),
    )


class ApiToolDefinition(BaseModel):
    """外部 HTTP API 工具完整定义。"""

    name: str = Field(min_length=1)
    display_name: str = Field(default="")
    description: str = Field(min_length=1)
    api_url: str = Field(min_length=1, description="支持 {tenantId} 形式的 Path 占位符")
    request_type: str = Field(default="POST", description="GET / POST / PUT / PATCH / DELETE")
    input_params_schema: dict[str, Any] = Field(default_factory=dict)
    api_params: list[ApiParamMapping] = Field(default_factory=list)
    auth_config: PluginAuthConfig = Field(default_factory=PluginAuthConfig)
    require_approval: bool = Field(default=False, description="是否需要人工审批确认后才可真正执行")
    timeout_seconds: int = Field(default=30, ge=1, le=300)


class McpServerConfig(BaseModel):
    """远程 MCP Server 挂载配置（基于 HTTP JSON-RPC 端点）。"""

    server_code: str = Field(min_length=1)
    endpoint_url: str = Field(min_length=1)
    headers: dict[str, str] = Field(default_factory=dict)
    require_approval: bool = Field(default=False)


class SkillReference(BaseModel):
    """挂载到智能体的技能包描述（实际文件存放在共享存储 skills/<skill_code>/ 下）。"""

    skill_code: str = Field(min_length=1)
    name: str = Field(min_length=1)
    description: str = Field(default="")
    skill_markdown: str = Field(default="", description="管理平台可直接随请求下发 SKILL.md 正文，也可由共享卷读取")


class ToolDebugRequest(BaseModel):
    """管理平台在线调试单个 API 工具的请求体。"""

    tool: ApiToolDefinition
    arguments: dict[str, Any] = Field(default_factory=dict)


class SkillMaterializeRequest(BaseModel):
    """将纯文本 SKILL.md 同步物化至共享存储 /skills/<skill_code>/ 的请求体。"""

    skill_code: str = Field(min_length=1)
    skill_markdown: str = Field(default="")


class SkillPackageExtractResult(BaseModel):
    """Skill ZIP 安全解压与共享存储物化结果。"""

    skill_code: str
    skill_markdown: str
    file_tree: list[str] = Field(default_factory=list)
    storage_dir: str
    node_id: str
