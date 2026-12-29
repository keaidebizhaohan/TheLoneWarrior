"""外部 Neo4j 图数据库长期记忆存储（仿 LightRAG 实体-关系三元组知识图谱）。"""

import logging

from neo4j import AsyncDriver, AsyncGraphDatabase

from agent_engine.schemas.memory import GraphRelationTriple

logger = logging.getLogger(__name__)


class Neo4jGraphStore:
    """无状态 Neo4j 知识图谱访问客户端。"""

    def __init__(self, uri: str | None, user: str, password: str) -> None:
        self._driver: AsyncDriver | None = None
        if uri:
            self._driver = AsyncGraphDatabase.driver(uri, auth=(user, password))

    @property
    def enabled(self) -> bool:
        return self._driver is not None

    async def close(self) -> None:
        if self._driver is not None:
            await self._driver.close()

    async def upsert_triples(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        triples: list[GraphRelationTriple],
    ) -> int:
        """将抽取出的实体-关系三元组幂等合并写入外部 Neo4j。"""
        if self._driver is None or not triples:
            return 0

        cypher = """
        UNWIND $rows AS row
        MERGE (s:MemoryEntity {
            space_id: $space_id,
            agent_code: $agent_code,
            user_id: $user_id,
            name: row.source_entity
        })
        MERGE (t:MemoryEntity {
            space_id: $space_id,
            agent_code: $agent_code,
            user_id: $user_id,
            name: row.target_entity
        })
        MERGE (s)-[r:MEMORY_REL {relation: row.relation}]->(t)
        SET r.summary = row.summary
        """
        rows = [item.model_dump() for item in triples]
        async with self._driver.session() as session:
            await session.run(
                cypher,
                space_id=space_id,
                agent_code=agent_code,
                user_id=user_id,
                rows=rows,
            )
        return len(rows)

    async def query_related_triples(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        keywords: list[str],
        limit: int = 10,
    ) -> list[GraphRelationTriple]:
        """按候选关键词在外部 Neo4j 中检索关联的实体关系子图。"""
        if self._driver is None or not keywords:
            return []

        cypher = """
        MATCH (s:MemoryEntity)-[r:MEMORY_REL]->(t:MemoryEntity)
        WHERE s.space_id = $space_id
          AND s.agent_code = $agent_code
          AND s.user_id = $user_id
          AND ANY(kw IN $keywords WHERE toLower(s.name) CONTAINS toLower(kw) OR toLower(t.name) CONTAINS toLower(kw))
        RETURN s.name AS source_entity, r.relation AS relation, t.name AS target_entity, coalesce(r.summary, '') AS summary
        LIMIT $limit
        """
        triples: list[GraphRelationTriple] = []
        async with self._driver.session() as session:
            result = await session.run(
                cypher,
                space_id=space_id,
                agent_code=agent_code,
                user_id=user_id,
                keywords=keywords,
                limit=limit,
            )
            records = await result.data()
            for rec in records:
                triples.append(
                    GraphRelationTriple(
                        source_entity=rec["source_entity"],
                        relation=rec["relation"],
                        target_entity=rec["target_entity"],
                        summary=rec["summary"],
                    )
                )
        return triples

    async def list_graph_snapshot(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        limit: int = 50,
    ) -> list[GraphRelationTriple]:
        """拉取当前用户与智能体在 Neo4j 中的记忆图谱快照，供管理平台可视化展示。"""
        if self._driver is None:
            return []

        cypher = """
        MATCH (s:MemoryEntity)-[r:MEMORY_REL]->(t:MemoryEntity)
        WHERE s.space_id = $space_id
          AND s.agent_code = $agent_code
          AND s.user_id = $user_id
        RETURN s.name AS source_entity, r.relation AS relation, t.name AS target_entity, coalesce(r.summary, '') AS summary
        LIMIT $limit
        """
        triples: list[GraphRelationTriple] = []
        async with self._driver.session() as session:
            result = await session.run(
                cypher,
                space_id=space_id,
                agent_code=agent_code,
                user_id=user_id,
                limit=limit,
            )
            for rec in await result.data():
                triples.append(GraphRelationTriple(**rec))
        return triples
