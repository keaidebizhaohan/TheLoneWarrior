"""基于 SQLAlchemy AsyncEngine 的外部无状态数据库访问层。

所有短期会话消息、人工审批挂起断点快照（Checkpointer）与长期语义记忆均落外部数据库，
Python 引擎节点进程内存不保留会话状态，支持任意多副本负载均衡。
"""

import json
import math
import uuid
from datetime import datetime, timezone
from pathlib import Path

from sqlalchemy import Column, Integer, MetaData, String, Table, Text, delete, select
from sqlalchemy.ext.asyncio import AsyncEngine, async_sessionmaker, create_async_engine

from agent_engine.schemas.agent import PendingApprovalSnapshot
from agent_engine.schemas.common import ChatMessage
from agent_engine.schemas.memory import MemoryRecord

metadata = MetaData()

session_messages_table = Table(
    "engine_session_messages",
    metadata,
    Column("id", Integer, primary_key=True, autoincrement=True),
    Column("session_id", String(128), nullable=False, index=True),
    Column("space_id", String(64), nullable=False),
    Column("agent_code", String(128), nullable=False),
    Column("user_id", String(128), nullable=False),
    Column("message_json", Text, nullable=False),
    Column("created_at", String(64), nullable=False),
)

approval_snapshots_table = Table(
    "engine_approval_snapshots",
    metadata,
    Column("run_id", String(128), primary_key=True),
    Column("session_id", String(128), nullable=False, index=True),
    Column("snapshot_json", Text, nullable=False),
    Column("created_at", String(64), nullable=False),
)

long_term_memories_table = Table(
    "engine_long_term_memories",
    metadata,
    Column("memory_id", String(64), primary_key=True),
    Column("space_id", String(64), nullable=False, index=True),
    Column("agent_code", String(128), nullable=False, index=True),
    Column("user_id", String(128), nullable=False, index=True),
    Column("content", Text, nullable=False),
    Column("keywords_json", Text, nullable=False),
    Column("embedding_json", Text, nullable=False),
    Column("created_at", String(64), nullable=False),
)


class ExternalDatabase:
    """外部关系型数据库异步仓储。"""

    def __init__(self, database_url: str) -> None:
        if database_url.startswith("sqlite+aiosqlite:///"):
            sqlite_path = database_url.replace("sqlite+aiosqlite:///", "", 1)
            Path(sqlite_path).parent.mkdir(parents=True, exist_ok=True)

        self._engine: AsyncEngine = create_async_engine(database_url, future=True)
        self._session_factory = async_sessionmaker(self._engine, expire_on_commit=False)

    async def init_schema(self) -> None:
        """应用启动时确保外部数据库表结构已就绪。"""
        # 使用异步事务连接执行建表 DDL，避免同步驱动阻塞事件循环。
        async with self._engine.begin() as conn:
            await conn.run_sync(metadata.create_all)

    async def close(self) -> None:
        """应用关闭时释放连接池。"""
        await self._engine.dispose()

    async def load_session_messages(self, session_id: str, limit: int = 30) -> list[ChatMessage]:
        """按时间顺序加载外部数据库中的会话上下文消息。"""
        stmt = (
            select(session_messages_table.c.message_json)
            .where(session_messages_table.c.session_id == session_id)
            .order_by(session_messages_table.c.id.desc())
            .limit(limit)
        )
        async with self._session_factory() as db:
            rows = (await db.execute(stmt)).scalars().all()

        # 查询按倒序取最近 limit 条，再反转为正常对话时间序。
        messages: list[ChatMessage] = []
        for raw_json in reversed(rows):
            messages.append(ChatMessage.model_validate_json(raw_json))
        return messages

    async def append_session_messages(
        self,
        session_id: str,
        space_id: str,
        agent_code: str,
        user_id: str,
        messages: list[ChatMessage],
    ) -> None:
        """将新产生的会话消息批量持久化到外部数据库。"""
        if not messages:
            return

        now_iso = datetime.now(timezone.utc).isoformat()
        payloads = []
        for msg in messages:
            payloads.append(
                {
                    "session_id": session_id,
                    "space_id": space_id,
                    "agent_code": agent_code,
                    "user_id": user_id,
                    "message_json": msg.model_dump_json(),
                    "created_at": now_iso,
                }
            )

        async with self._session_factory() as db:
            async with db.begin():
                await db.execute(session_messages_table.insert(), payloads)

    async def delete_session_data(self, session_id: str) -> int:
        """删除指定会话在外部数据库中的全部历史消息与残留审批断点快照。"""
        async with self._session_factory() as db:
            async with db.begin():
                msg_result = await db.execute(
                    delete(session_messages_table).where(
                        session_messages_table.c.session_id == session_id
                    )
                )
                await db.execute(
                    delete(approval_snapshots_table).where(
                        approval_snapshots_table.c.session_id == session_id
                    )
                )
                return int(msg_result.rowcount or 0)

    async def save_approval_snapshot(self, snapshot: PendingApprovalSnapshot) -> None:
        """保存触发人工审批时的图运行快照，使任意节点都能恢复执行。"""
        now_iso = datetime.now(timezone.utc).isoformat()
        async with self._session_factory() as db:
            async with db.begin():
                await db.execute(
                    delete(approval_snapshots_table).where(
                        approval_snapshots_table.c.run_id == snapshot.run_id
                    )
                )
                await db.execute(
                    approval_snapshots_table.insert().values(
                        run_id=snapshot.run_id,
                        session_id=snapshot.session_id,
                        snapshot_json=snapshot.model_dump_json(),
                        created_at=now_iso,
                    )
                )

    async def pop_approval_snapshot(self, run_id: str) -> PendingApprovalSnapshot | None:
        """取出并删除人工审批挂起快照。"""
        stmt = select(approval_snapshots_table.c.snapshot_json).where(
            approval_snapshots_table.c.run_id == run_id
        )
        async with self._session_factory() as db:
            async with db.begin():
                raw_json = (await db.execute(stmt)).scalar_one_or_none()
                if raw_json is None:
                    return None
                await db.execute(
                    delete(approval_snapshots_table).where(
                        approval_snapshots_table.c.run_id == run_id
                    )
                )
        return PendingApprovalSnapshot.model_validate_json(raw_json)

    async def insert_long_term_memory(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        content: str,
        keywords: list[str],
        embedding: list[float],
    ) -> MemoryRecord:
        """写入一条隔离于 (space_id, agent_code, user_id) 的长期语义记忆。"""
        memory_id = uuid.uuid4().hex
        now_iso = datetime.now(timezone.utc).isoformat()
        async with self._session_factory() as db:
            async with db.begin():
                await db.execute(
                    long_term_memories_table.insert().values(
                        memory_id=memory_id,
                        space_id=space_id,
                        agent_code=agent_code,
                        user_id=user_id,
                        content=content,
                        keywords_json=json.dumps(keywords, ensure_ascii=False),
                        embedding_json=json.dumps(embedding),
                        created_at=now_iso,
                    )
                )
        return MemoryRecord(
            memory_id=memory_id,
            space_id=space_id,
            agent_code=agent_code,
            user_id=user_id,
            content=content,
            keywords=keywords,
            score=1.0,
            created_at=now_iso,
        )

    async def search_long_term_memories(
        self,
        space_id: str,
        agent_code: str,
        user_id: str,
        query: str,
        query_embedding: list[float],
        top_k: int = 5,
    ) -> list[MemoryRecord]:
        """按语义向量余弦相似度与关键词重合度联合检索长期记忆。"""
        stmt = (
            select(long_term_memories_table)
            .where(long_term_memories_table.c.space_id == space_id)
            .where(long_term_memories_table.c.agent_code == agent_code)
            .where(long_term_memories_table.c.user_id == user_id)
            .order_by(long_term_memories_table.c.created_at.desc())
            .limit(200)
        )
        async with self._session_factory() as db:
            rows = (await db.execute(stmt)).mappings().all()

        query_lower = query.lower()
        scored_records: list[MemoryRecord] = []
        for row in rows:
            keywords: list[str] = json.loads(row["keywords_json"])
            stored_embedding: list[float] = json.loads(row["embedding_json"])

            vector_score = _cosine_similarity(query_embedding, stored_embedding)
            lexical_score = _lexical_overlap_score(query_lower, row["content"].lower(), keywords)
            combined_score = round(vector_score * 0.65 + lexical_score * 0.35, 4)

            if combined_score > 0.05:
                scored_records.append(
                    MemoryRecord(
                        memory_id=row["memory_id"],
                        space_id=row["space_id"],
                        agent_code=row["agent_code"],
                        user_id=row["user_id"],
                        content=row["content"],
                        keywords=keywords,
                        score=combined_score,
                        created_at=row["created_at"],
                    )
                )

        scored_records.sort(key=lambda item: item.score, reverse=True)
        return scored_records[:top_k]


def _cosine_similarity(vec_a: list[float], vec_b: list[float]) -> float:
    """计算两个同维向量的余弦相似度。"""
    if not vec_a or not vec_b or len(vec_a) != len(vec_b):
        return 0.0
    dot = 0.0
    norm_a = 0.0
    norm_b = 0.0
    for a_val, b_val in zip(vec_a, vec_b):
        dot += a_val * b_val
        norm_a += a_val * a_val
        norm_b += b_val * b_val
    denom = math.sqrt(norm_a) * math.sqrt(norm_b)
    if denom == 0.0:
        return 0.0
    return max(0.0, dot / denom)


def _lexical_overlap_score(query_lower: str, content_lower: str, keywords: list[str]) -> float:
    """计算查询串与记忆文本/关键词的字面匹配得分，作为无外部 Embedding 模型时的可靠相关性信号。"""
    hit_chars = 0
    unique_chars = set(query_lower.strip())
    if not unique_chars:
        return 0.0
    for ch in unique_chars:
        if ch.strip() and ch in content_lower:
            hit_chars += 1
    char_ratio = hit_chars / len(unique_chars)

    keyword_bonus = 0.0
    for kw in keywords:
        if kw.lower() in query_lower:
            keyword_bonus += 0.25
    return min(1.0, char_ratio * 0.7 + keyword_bonus)
