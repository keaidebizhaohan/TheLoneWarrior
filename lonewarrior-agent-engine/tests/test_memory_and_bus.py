"""验证无状态会话持久化、长期记忆租户隔离检索与流式断线重连总线。"""

from pathlib import Path

from agent_engine.memory.memory_service import StatelessMemoryService
from agent_engine.schemas.common import ChatMessage, StreamChunk
from agent_engine.schemas.memory import MemoryIngestRequest, MemoryQueryRequest
from agent_engine.storage.database import ExternalDatabase
from agent_engine.storage.neo4j_graph import Neo4jGraphStore
from agent_engine.storage.redis_bus import DistributedStreamBus


async def test_stateless_session_and_long_term_memory_isolation(tmp_path: Path) -> None:
    db_url = f"sqlite+aiosqlite:///{tmp_path / 'mem.db'}"
    db1 = ExternalDatabase(db_url)
    await db1.init_schema()
    mem_svc_node1 = StatelessMemoryService(db1, Neo4jGraphStore(None, "neo4j", ""))

    await mem_svc_node1.save_turn_messages(
        session_id="sess_cross_node",
        space_id="space_1",
        agent_code="ops_bot",
        user_id="user_1",
        messages=[
            ChatMessage(role="user", content="请记住生产集群网关端口是 18000"),
            ChatMessage(role="assistant", content="好的，已记录生产集群网关端口为 18000"),
        ],
    )
    await mem_svc_node1.ingest_memory(
        MemoryIngestRequest(
            space_id="space_1",
            agent_code="ops_bot",
            user_id="user_1",
            content="核心运维规范：生产集群 Nginx 内部引擎网关监听端口是 18000，采用 session_id 一致性哈希",
        )
    )
    await db1.close()

    # 模拟请求被负载均衡到全新的第二个 Python 实例（仅连接同一个外部数据库）
    db2 = ExternalDatabase(db_url)
    mem_svc_node2 = StatelessMemoryService(db2, Neo4jGraphStore(None, "neo4j", ""))

    history = await mem_svc_node2.load_history("sess_cross_node")
    assert len(history) == 2
    assert "18000" in history[0].content

    hit = await mem_svc_node2.query_memory(
        MemoryQueryRequest(
            space_id="space_1",
            agent_code="ops_bot",
            user_id="user_1",
            query="生产集群网关端口是多少？",
        )
    )
    assert len(hit.semantic_memories) == 1
    assert "18000" in hit.semantic_memories[0].content

    # 验证不同 user_id 之间严格隔离，不会串记忆
    other_user_hit = await mem_svc_node2.query_memory(
        MemoryQueryRequest(
            space_id="space_1",
            agent_code="ops_bot",
            user_id="user_2",
            query="生产集群网关端口是多少？",
        )
    )
    assert len(other_user_hit.semantic_memories) == 0
    await db2.close()


async def test_stream_bus_stop_and_reconnect_replay() -> None:
    bus = DistributedStreamBus(redis_url=None)
    await bus.publish_chunk(
        StreamChunk(event_type="RUN_STARTED", run_id="r1", session_id="s1", node_id="n1", sequence=1)
    )
    await bus.publish_chunk(
        StreamChunk(event_type="TEXT_DELTA", run_id="r1", session_id="s1", node_id="n1", sequence=2, delta="你好")
    )
    await bus.publish_chunk(
        StreamChunk(event_type="RUN_FINISHED", run_id="r1", session_id="s1", node_id="n1", sequence=3)
    )

    replayed = [c async for c in bus.replay_and_subscribe("r1", after_sequence=1)]
    assert [c.event_type for c in replayed] == ["TEXT_DELTA", "RUN_FINISHED"]
    assert replayed[0].delta == "你好"

    assert not await bus.is_stopped("r2")
    await bus.mark_stopped("r2")
    assert await bus.is_stopped("r2")
    await bus.close()
