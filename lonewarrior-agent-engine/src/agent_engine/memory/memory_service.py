"""整合外部数据库语义记忆与外部 Neo4j 知识图谱的无状态记忆服务。"""

import asyncio
import hashlib
import logging
import re

from agent_engine.schemas.common import ChatMessage
from agent_engine.schemas.memory import (
    GraphRelationTriple,
    MemoryIngestRequest,
    MemoryQueryRequest,
    MemoryQueryResult,
    MemoryRecord,
)
from agent_engine.storage.database import ExternalDatabase
from agent_engine.storage.neo4j_graph import Neo4jGraphStore

logger = logging.getLogger(__name__)

TOKEN_PATTERN = re.compile(r"[\u4e00-\u9fff]{2,}|[A-Za-z0-9_-]{2,}")
RELATION_PATTERNS = [
    re.compile(r"([\u4e00-\u9fffA-Za-z0-9_-]{2,16})(?:是|属于|负责|偏好|使用|依赖)([\u4e00-\u9fffA-Za-z0-9_-]{2,24})"),
]


class StatelessMemoryService:
    """无状态会话与长期记忆统一门面。"""

    def __init__(self, db: ExternalDatabase, neo4j_store: Neo4jGraphStore) -> None:
        self._db = db
        self._neo4j = neo4j_store

    async def load_history(self, session_id: str, limit: int = 24) -> list[ChatMessage]:
        """从外部数据库读取短期多轮对话上下文。"""
        return await self._db.load_session_messages(session_id=session_id, limit=limit)

    async def delete_session(self, session_id: str) -> int:
        """清理指定会话在外部数据库中的历史消息与挂起快照。"""
        return await self._db.delete_session_data(session_id=session_id)

    async def save_turn_messages(
        self,
        session_id: str,
        space_id: str,
        agent_code: str,
        user_id: str,
        messages: list[ChatMessage],
    ) -> None:
        """将本轮用户提问与智能体工具/最终回复持久化到外部数据库。"""
        await self._db.append_session_messages(
            session_id=session_id,
            space_id=space_id,
            agent_code=agent_code,
            user_id=user_id,
            messages=messages,
        )

    async def ingest_memory(self, req: MemoryIngestRequest) -> MemoryRecord:
        """写入一条长期记忆：同时落外部关系库语义表与外部 Neo4j 图数据库。"""
        keywords = extract_keywords(req.content)
        embedding = build_deterministic_embedding(req.content)
        triples = list(req.triples)
        if not triples:
            triples = extract_heuristic_triples(req.content)

        # 并发写入外部关系型数据库与外部 Neo4j 图数据库，两个网络 I/O 互不依赖，用 gather 缩短总耗时。
        record_task = self._db.insert_long_term_memory(
            space_id=req.space_id,
            agent_code=req.agent_code,
            user_id=req.user_id,
            content=req.content,
            keywords=keywords,
            embedding=embedding,
        )
        graph_task = self._save_triples_safely(req.space_id, req.agent_code, req.user_id, triples)
        record, _ = await asyncio.gather(record_task, graph_task)
        return record

    async def query_memory(self, req: MemoryQueryRequest) -> MemoryQueryResult:
        """双路并发检索长期记忆：外部 DB 语义相似度 + 外部 Neo4j 图谱关系三元组。"""
        keywords = extract_keywords(req.query)
        query_embedding = build_deterministic_embedding(req.query)

        # 并发发起外部数据库检索与 Neo4j 子图检索，由当前协程统一 await 聚合结果。
        semantic_task = self._db.search_long_term_memories(
            space_id=req.space_id,
            agent_code=req.agent_code,
            user_id=req.user_id,
            query=req.query,
            query_embedding=query_embedding,
            top_k=req.top_k,
        )
        graph_task = self._query_triples_safely(
            space_id=req.space_id,
            agent_code=req.agent_code,
            user_id=req.user_id,
            keywords=keywords,
            limit=req.top_k * 2,
        )
        semantic_memories, graph_triples = await asyncio.gather(semantic_task, graph_task)
        return MemoryQueryResult(
            semantic_memories=semantic_memories,
            graph_triples=graph_triples,
        )

    async def auto_memorize_dialogue(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        user_query: str,
        assistant_answer: str,
    ) -> None:
        """对话结束后提炼有价值的上下文事实写入外部长期记忆库。"""
        summary = f"用户诉求: {user_query.strip()} | 核心结论: {assistant_answer.strip()[:300]}"
        await self.ingest_memory(
            MemoryIngestRequest(
                space_id=space_id,
                agent_code=agent_code,
                user_id=user_id,
                content=summary,
            )
        )

    async def get_graph_snapshot(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
    ) -> list[GraphRelationTriple]:
        """获取 Neo4j 知识图谱三元组列表。"""
        return await self._query_snapshot_safely(space_id, agent_code, user_id)

    async def _save_triples_safely(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        triples: list[GraphRelationTriple],
    ) -> None:
        if not self._neo4j.enabled or not triples:
            return
        try:
            await self._neo4j.upsert_triples(space_id, agent_code, user_id, triples)
        except Exception:
            logger.exception("写入外部 Neo4j 图谱记忆失败，已保留数据库语义记忆")

    async def _query_triples_safely(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        keywords: list[str],
        limit: int,
    ) -> list[GraphRelationTriple]:
        if not self._neo4j.enabled:
            return []
        try:
            return await self._neo4j.query_related_triples(space_id, agent_code, user_id, keywords, limit)
        except Exception:
            logger.exception("查询外部 Neo4j 图谱记忆失败，降级仅返回数据库语义记忆")
            return []

    async def _query_snapshot_safely(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
    ) -> list[GraphRelationTriple]:
        if not self._neo4j.enabled:
            return []
        try:
            return await self._neo4j.list_graph_snapshot(space_id, agent_code, user_id)
        except Exception:
            logger.exception("拉取外部 Neo4j 图谱快照失败")
            return []


def extract_keywords(text: str, max_count: int = 12) -> list[str]:
    """提取中英文关键词词元，用于精确召回与 Neo4j 实体匹配。"""
    seen: set[str] = set()
    keywords: list[str] = []
    for match in TOKEN_PATTERN.findall(text):
        token = match.lower()
        if token not in seen:
            seen.add(token)
            keywords.append(token)
        if len(keywords) >= max_count:
            break
    return keywords


def extract_heuristic_triples(text: str) -> list[GraphRelationTriple]:
    """从对话摘要中轻量提取结构化三元组落入 Neo4j。"""
    triples: list[GraphRelationTriple] = []
    for pattern in RELATION_PATTERNS:
        for src, dst in pattern.findall(text):
            triples.append(
                GraphRelationTriple(
                    source_entity=src.strip(),
                    relation="关联属性",
                    target_entity=dst.strip(),
                    summary=text[:120],
                )
            )
    return triples


def build_deterministic_embedding(text: str, dim: int = 64) -> list[float]:
    """基于字符 2-gram 特征哈希生成轻量归一化向量，无需绑定特定云端 Embedding 即可支持相似度检索。"""
    vec = [0.0] * dim
    normalized = text.lower().strip()
    if not normalized:
        return vec

    grams: list[str] = []
    for idx in range(len(normalized)):
        grams.append(normalized[idx])
        if idx + 1 < len(normalized):
            grams.append(normalized[idx : idx + 2])

    for gram in grams:
        digest = hashlib.md5(gram.encode("utf-8")).digest()
        bucket = digest[0] % dim
        sign = 1.0 if (digest[1] % 2 == 0) else -1.0
        vec[bucket] += sign

    norm = sum(val * val for val in vec) ** 0.5
    if norm == 0.0:
        return vec
    return [round(val / norm, 6) for val in vec]
