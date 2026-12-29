"""LightRAG 知识库框架无状态入库与多模式检索请求/响应实体定义（统一继承 Pydantic BaseModel）。"""

from pydantic import BaseModel, Field

from agent_engine.schemas.common import LlmModelConfig

SUPPORTED_LIGHTRAG_MODES = ("naive", "local", "global", "hybrid", "mix")


class LightRagInsertRequest(BaseModel):
    """向指定空间的 LightRAG 知识库写入文档并构建向量与知识图谱索引的请求体。"""

    space_id: str = Field(default="default", min_length=1)
    kb_code: str = Field(min_length=1, description="知识库唯一编码")
    doc_id: str | None = Field(default=None, description="可选的外部文档唯一标识")
    title: str = Field(default="untitled", description="文档标题，作为引用来源标识")
    content: str = Field(min_length=1, description="待分块并抽取实体关系图谱的文档正文")
    model: LlmModelConfig | None = Field(
        default=None,
        description="用于实体关系抽取的大模型配置；未传时使用内置确定性抽取器",
    )


class LightRagInsertResult(BaseModel):
    """LightRAG 文档入库构建结果。"""

    space_id: str
    kb_code: str
    workspace: str
    title: str
    char_length: int
    status: str = Field(default="INDEXED")
    node_id: str


class LightRagQueryRequest(BaseModel):
    """LightRAG 多模式知识检索请求体（支持 naive / local / global / hybrid / mix）。"""

    space_id: str = Field(default="default", min_length=1)
    kb_codes: list[str] = Field(default_factory=list, description="目标知识库编码列表；为空时检索空间下全部已建库工作区")
    query: str = Field(min_length=1, description="检索问题或关键词")
    mode: str = Field(
        default="hybrid",
        description="检索模式：naive(纯向量分块) / local(局部实体) / global(全局关系) / hybrid(双路混合) / mix(图谱+向量融合)",
    )
    top_k: int = Field(default=20, ge=1, le=100)
    chunk_top_k: int = Field(default=10, ge=1, le=100)
    only_need_context: bool = Field(
        default=False,
        description="True 时仅返回 LightRAG 召回的原始图谱与文本分块上下文，不经过服务端二次总结",
    )
    response_type: str = Field(default="Multiple Paragraphs")
    model: LlmModelConfig | None = Field(default=None)


class LightRagWorkspaceItem(BaseModel):
    """共享存储下单个已初始化的 LightRAG 知识库工作区元数据。"""

    space_id: str
    kb_code: str
    workspace: str
    storage_files: list[str] = Field(default_factory=list)


class LightRagQueryResult(BaseModel):
    """LightRAG 检索输出响应体。"""

    space_id: str
    kb_codes: list[str]
    mode: str
    query: str
    answer: str
    node_id: str


class LightRagGraphNode(BaseModel):
    """LightRAG 知识图谱单个实体节点。"""

    entity_id: str
    entity_type: str = Field(default="concept")
    description: str = Field(default="")
    source_title: str = Field(default="")
    degree: int = Field(default=0, ge=0)


class LightRagGraphEdge(BaseModel):
    """LightRAG 知识图谱实体间关系边。"""

    source: str
    target: str
    weight: float = Field(default=1.0)
    keywords: str = Field(default="")
    description: str = Field(default="")


class LightRagGraphSnapshot(BaseModel):
    """供管理平台可视化渲染的 LightRAG 知识图谱拓扑快照。"""

    space_id: str
    kb_code: str
    total_nodes: int = Field(default=0, ge=0)
    total_edges: int = Field(default=0, ge=0)
    nodes: list[LightRagGraphNode] = Field(default_factory=list)
    edges: list[LightRagGraphEdge] = Field(default_factory=list)
    node_id: str
