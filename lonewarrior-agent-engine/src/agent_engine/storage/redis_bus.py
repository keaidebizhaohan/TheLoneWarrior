"""基于外部 Redis 的跨节点流式事件缓冲（断线重连）与停止信号协调总线。

生产集群部署时通过 Redis List + Key TTL + Pub/Sub 实现跨 Python 实例的：
1. `/stop` 跨节点停止正在执行的 LangGraph 任务
2. `/reconnect` 客户端断线后从任意节点重放已产出的 SSE Chunk 并继续消费后续帧
本地开发/单测未配置 Redis 时，自动使用同接口的进程内异步协调器。
"""

import asyncio
from collections.abc import AsyncIterator

from redis.asyncio import Redis

from agent_engine.schemas.common import StreamChunk

TERMINAL_EVENTS = {"RUN_FINISHED", "RUN_ERROR", "APPROVAL_REQUIRED"}


class DistributedStreamBus:
    """跨节点流式运行协调器。"""

    def __init__(self, redis_url: str | None = None) -> None:
        self._redis: Redis | None = Redis.from_url(redis_url, decode_responses=True) if redis_url else None

        # 内存回退态：仅在未配置外部 Redis 时使用。
        # _mem_lock 用于保护 _mem_history、_mem_stopped 与 _mem_subscribers 三个共享字典的并发读写，
        # 避免生产协程与断线重连消费协程在同一时刻修改订阅列表产生竞态。
        self._mem_lock = asyncio.Lock()
        self._mem_history: dict[str, list[StreamChunk]] = {}
        self._mem_stopped: set[str] = set()
        self._mem_subscribers: dict[str, list[asyncio.Queue[StreamChunk | None]]] = {}

    async def close(self) -> None:
        """关闭外部 Redis 连接池。"""
        if self._redis is not None:
            await self._redis.aclose()

    async def mark_stopped(self, run_id: str) -> None:
        """标记某个 run_id 需要立即停止（支持跨节点生效）。"""
        if self._redis is not None:
            await self._redis.set(f"lw:stop:{run_id}", "1", ex=3600)
            return

        async with self._mem_lock:
            self._mem_stopped.add(run_id)

    async def is_stopped(self, run_id: str) -> bool:
        """检查某个 run_id 是否已被请求停止。"""
        if self._redis is not None:
            flag = await self._redis.get(f"lw:stop:{run_id}")
            return flag == "1"

        async with self._mem_lock:
            return run_id in self._mem_stopped

    async def publish_chunk(self, chunk: StreamChunk) -> None:
        """发布一帧 SSE 事件：写入历史缓冲（供断线重连）并推送给实时订阅消费者。"""
        run_id = chunk.run_id
        is_terminal = chunk.event_type in TERMINAL_EVENTS

        if self._redis is not None:
            raw_json = chunk.model_dump_json()
            history_key = f"lw:chunks:{run_id}"
            channel_key = f"lw:channel:{run_id}"
            await self._redis.rpush(history_key, raw_json)
            await self._redis.expire(history_key, 3600)
            await self._redis.publish(channel_key, raw_json)
            return

        # 内存模式下持有 _mem_lock，保证历史追加与向各订阅队列广播帧的顺序一致。
        async with self._mem_lock:
            history = self._mem_history.setdefault(run_id, [])
            history.append(chunk)
            subscribers = list(self._mem_subscribers.get(run_id, []))

        for queue in subscribers:
            await queue.put(chunk)
            if is_terminal:
                # 收到终止事件后放入 None 哨兵，通知所有消费协程正常退出循环，防止永久挂起。
                await queue.put(None)

    async def replay_and_subscribe(
        self,
        run_id: str,
        after_sequence: int = -1,
        max_idle_seconds: float = 90.0,
    ) -> AsyncIterator[StreamChunk]:
        """重放 after_sequence 之后的历史 SSE 帧，若运行尚未结束则继续实时流式输出后续帧。

        当超过 max_idle_seconds 仍未收到新事件且上游可能已异常宕机时，主动结束订阅避免连接挂死泄漏。
        """
        if self._redis is not None:
            async for item in self._replay_from_redis(run_id, after_sequence, max_idle_seconds):
                yield item
            return

        # 队列用于接收注册时刻之后后台图执行协程继续生产的实时事件；None 为流结束哨兵。
        live_queue: asyncio.Queue[StreamChunk | None] = asyncio.Queue()
        already_finished = False

        async with self._mem_lock:
            cached_chunks = list(self._mem_history.get(run_id, []))
            if cached_chunks and cached_chunks[-1].event_type in TERMINAL_EVENTS:
                already_finished = True
            else:
                self._mem_subscribers.setdefault(run_id, []).append(live_queue)

        last_seq = after_sequence
        known_session_id = "unknown"
        for item in cached_chunks:
            known_session_id = item.session_id
            if item.sequence > last_seq:
                last_seq = item.sequence
                yield item

        if already_finished:
            return

        try:
            while True:
                try:
                    # 设置等待超时防止生产方意外崩溃未投递 None 哨兵导致消费协程永久挂起。
                    chunk = await asyncio.wait_for(live_queue.get(), timeout=max_idle_seconds)
                except TimeoutError:
                    yield StreamChunk(
                        event_type="RUN_ERROR",
                        run_id=run_id,
                        session_id=known_session_id,
                        node_id="stream-bus",
                        sequence=max(0, last_seq) + 1,
                        delta="等待上游引擎流式事件超时，已自动断开重连订阅",
                    )
                    break
                if chunk is None:
                    break
                known_session_id = chunk.session_id
                if chunk.sequence > last_seq:
                    last_seq = chunk.sequence
                    yield chunk
                if chunk.event_type in TERMINAL_EVENTS:
                    break
        finally:
            # 消费者退出（含客户端主动断开 SSE 连接）时从订阅列表移除队列，防止内存泄漏。
            async with self._mem_lock:
                subs = self._mem_subscribers.get(run_id, [])
                if live_queue in subs:
                    subs.remove(live_queue)

    async def _replay_from_redis(
        self,
        run_id: str,
        after_sequence: int,
        max_idle_seconds: float,
    ) -> AsyncIterator[StreamChunk]:
        """从外部 Redis List 回放历史帧，并通过 Redis Pub/Sub 续接未完结的实时帧（含空闲超时保护）。"""
        assert self._redis is not None
        history_key = f"lw:chunks:{run_id}"
        channel_key = f"lw:channel:{run_id}"
        poll_interval = min(15.0, max_idle_seconds)
        idle_elapsed = 0.0

        # 先建立 Pub/Sub 订阅，再读 Redis List 快照，避免快照与订阅切换瞬间漏掉中间帧。
        pubsub = self._redis.pubsub()
        await pubsub.subscribe(channel_key)
        try:
            raw_items = await self._redis.lrange(history_key, 0, -1)
            last_seq = after_sequence
            known_session_id = "unknown"
            for raw in raw_items:
                chunk = StreamChunk.model_validate_json(raw)
                known_session_id = chunk.session_id
                if chunk.sequence > last_seq:
                    last_seq = chunk.sequence
                    yield chunk
                if chunk.event_type in TERMINAL_EVENTS:
                    return

            while True:
                # 周期性醒来检查停止标志与累计空闲时长，避免上游节点崩溃未发终止帧导致永久阻塞。
                message = await pubsub.get_message(ignore_subscribe_messages=True, timeout=poll_interval)
                if message is None:
                    idle_elapsed += poll_interval
                    if await self.is_stopped(run_id):
                        yield StreamChunk(
                            event_type="RUN_ERROR",
                            run_id=run_id,
                            session_id=known_session_id,
                            node_id="redis-bus",
                            sequence=max(0, last_seq) + 1,
                            delta="任务已被停止信号中断",
                        )
                        return
                    if idle_elapsed >= max_idle_seconds:
                        yield StreamChunk(
                            event_type="RUN_ERROR",
                            run_id=run_id,
                            session_id=known_session_id,
                            node_id="redis-bus",
                            sequence=max(0, last_seq) + 1,
                            delta=f"等待上游事件超过 {int(max_idle_seconds)} 秒无响应，已自动释放订阅",
                        )
                        return
                    continue

                idle_elapsed = 0.0
                chunk = StreamChunk.model_validate_json(message["data"])
                known_session_id = chunk.session_id
                if chunk.sequence > last_seq:
                    last_seq = chunk.sequence
                    yield chunk
                if chunk.event_type in TERMINAL_EVENTS:
                    return
        finally:
            await pubsub.unsubscribe(channel_key)
            await pubsub.aclose()
