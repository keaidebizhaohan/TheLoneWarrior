"""微服务运行环境配置，统一使用 Pydantic BaseModel 定义。"""

import os
import socket
from pathlib import Path

from pydantic import BaseModel, Field


class EngineSettings(BaseModel):
    """无状态 Python 引擎全局配置。"""

    node_id: str = Field(description="当前无状态引擎实例标识，用于网关负载均衡诊断")
    host: str = Field(default="0.0.0.0")
    port: int = Field(default=8001, ge=1, le=65535)

    # 外部持久化数据库地址（生产推荐 postgresql+asyncpg://...，本地开发默认落外部数据目录 SQLite）
    database_url: str = Field(description="SQLAlchemy 异步数据库连接串")
    # 外部 Redis 地址（用于跨节点 SSE 流缓冲、断线重连、停止信号广播与审批状态协同；为空则退回单机内存总线）
    redis_url: str | None = Field(default=None)
    # 外部 Neo4j 图数据库配置（用于长期知识图谱记忆存储与多跳检索；为空则仅启用语义向量记忆）
    neo4j_uri: str | None = Field(default=None)
    neo4j_user: str = Field(default="neo4j")
    neo4j_password: str = Field(default="")

    # 沙箱模式：docker_shared（容器隔离 + 共享存储卷）或 local_sticky（受限子进程 + Nginx Sticky Session）
    sandbox_mode: str = Field(default="local_sticky")
    sandbox_docker_image: str = Field(default="python:3.12-slim")
    sandbox_timeout_seconds: int = Field(default=30, ge=1, le=600)
    shared_storage_root: str = Field(description="共享存储根目录（挂载 NFS / CephFS / 共享卷）")


def load_settings() -> EngineSettings:
    """从环境变量加载一次配置并完成边界校验。"""
    default_root = str((Path.cwd() / ".lw_shared_storage").resolve())
    storage_root = os.getenv("ENGINE_SHARED_STORAGE_ROOT", default_root)
    default_db_path = Path(storage_root) / "engine_state.db"
    default_db_url = f"sqlite+aiosqlite:///{default_db_path}"

    return EngineSettings(
        node_id=os.getenv("ENGINE_NODE_ID", socket.gethostname()),
        host=os.getenv("ENGINE_HOST", "0.0.0.0"),
        port=int(os.getenv("ENGINE_PORT", "8001")),
        database_url=os.getenv("ENGINE_DATABASE_URL", default_db_url),
        redis_url=os.getenv("ENGINE_REDIS_URL") or None,
        neo4j_uri=os.getenv("ENGINE_NEO4J_URI") or None,
        neo4j_user=os.getenv("ENGINE_NEO4J_USER", "neo4j"),
        neo4j_password=os.getenv("ENGINE_NEO4J_PASSWORD", ""),
        sandbox_mode=os.getenv("ENGINE_SANDBOX_MODE", "local_sticky"),
        sandbox_docker_image=os.getenv("ENGINE_SANDBOX_DOCKER_IMAGE", "python:3.12-slim"),
        sandbox_timeout_seconds=int(os.getenv("ENGINE_SANDBOX_TIMEOUT", "30")),
        shared_storage_root=storage_root,
    )
