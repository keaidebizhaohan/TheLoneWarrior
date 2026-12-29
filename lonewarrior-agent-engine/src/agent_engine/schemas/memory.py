"""无状态会话历史与外部长期记忆（向量语义 + Neo4j 图谱三元组）实体定义。"""

from pydantic import BaseModel, Field


class GraphRelationTriple(BaseModel):
    """存储在外部 Neo4j 中的实体-关系-实体知识三元组。"""

    source_entity: str = Field(min_length=1)
    relation: str = Field(min_length=1)
    target_entity: str = Field(min_length=1)
    summary: str = Field(default="")


class MemoryRecord(BaseModel):
    """外部数据库持久化的单条长期语义记忆。"""

    memory_id: str = Field(min_length=1)
    space_id: str = Field(min_length=1)
    agent_code: str = Field(min_length=1)
    user_id: str = Field(min_length=1)
    content: str = Field(min_length=1)
    keywords: list[str] = Field(default_factory=list)
    score: float = Field(default=0.0)
    created_at: str = Field(default="")


class MemoryIngestRequest(BaseModel):
    """手动或对话后写入外部长期记忆的请求体。"""

    space_id: str = Field(default="default")
    agent_code: str = Field(min_length=1)
    user_id: str = Field(min_length=1)
    content: str = Field(min_length=1)
    triples: list[GraphRelationTriple] = Field(default_factory=list)


class MemoryQueryRequest(BaseModel):
    """检索外部长期记忆（语义记忆 + Neo4j 知识图谱）请求体。"""

    space_id: str = Field(default="default")
    agent_code: str = Field(min_length=1)
    user_id: str = Field(min_length=1)
    query: str = Field(min_length=1)
    top_k: int = Field(default=5, ge=1, le=20)


class MemoryQueryResult(BaseModel):
    """双路长期记忆检索聚合结果。"""

    semantic_memories: list[MemoryRecord] = Field(default_factory=list)
    graph_triples: list[GraphRelationTriple] = Field(default_factory=list)
