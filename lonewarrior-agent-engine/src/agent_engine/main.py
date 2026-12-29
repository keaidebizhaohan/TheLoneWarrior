"""FastAPI 应用装配与无状态服务生命周期入口。"""

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from agent_engine.api.routes import router
from agent_engine.config import EngineSettings, load_settings
from agent_engine.graphs.agent_graph import StatelessAgentRunner
from agent_engine.graphs.workflow_graph import StatelessWorkflowRunner
from agent_engine.knowledge.lightrag_service import StatelessLightRagService
from agent_engine.llm.openai_client import OpenAiCompatibleClient
from agent_engine.memory.memory_service import StatelessMemoryService
from agent_engine.sandbox.sandbox_manager import SandboxManager
from agent_engine.storage.database import ExternalDatabase
from agent_engine.storage.neo4j_graph import Neo4jGraphStore
from agent_engine.storage.redis_bus import DistributedStreamBus


class ServiceContainer:
    """集中持有无状态基础设施客户端与 LangGraph 运行器。"""

    def __init__(self, settings: EngineSettings) -> None:
        self.settings = settings
        self.db = ExternalDatabase(settings.database_url)
        self.stream_bus = DistributedStreamBus(settings.redis_url)
        self.neo4j_store = Neo4jGraphStore(
            uri=settings.neo4j_uri,
            user=settings.neo4j_user,
            password=settings.neo4j_password,
        )
        self.memory_service = StatelessMemoryService(self.db, self.neo4j_store)
        self.sandbox_manager = SandboxManager(settings)
        self.llm_client = OpenAiCompatibleClient()
        self.lightrag_service = StatelessLightRagService(settings, self.llm_client)
        self.agent_runner = StatelessAgentRunner(
            settings=settings,
            db=self.db,
            stream_bus=self.stream_bus,
            memory_service=self.memory_service,
            sandbox_manager=self.sandbox_manager,
            llm_client=self.llm_client,
            lightrag_service=self.lightrag_service,
        )
        self.workflow_runner = StatelessWorkflowRunner(
            settings=settings,
            stream_bus=self.stream_bus,
            memory_service=self.memory_service,
            sandbox_manager=self.sandbox_manager,
            llm_client=self.llm_client,
            lightrag_service=self.lightrag_service,
        )

    async def startup(self) -> None:
        await self.db.init_schema()

    async def shutdown(self) -> None:
        await self.lightrag_service.shutdown()
        await self.stream_bus.close()
        await self.neo4j_store.close()
        await self.db.close()


def create_app(custom_settings: EngineSettings | None = None) -> FastAPI:
    """构建 FastAPI 实例（支持测试时注入隔离配置）。"""
    settings = custom_settings or load_settings()
    container = ServiceContainer(settings)

    @asynccontextmanager
    async def lifespan(app_instance: FastAPI) -> AsyncIterator[None]:
        await container.startup()
        app_instance.state.container = container
        try:
            yield
        finally:
            await container.shutdown()

    application = FastAPI(
        title="LoneWarrior Stateless Agent & Workflow Engine",
        version="1.0.0",
        description="精简无状态 AI Agent / DAG 工作流 / 安全沙箱 / 外部长期记忆微服务",
        lifespan=lifespan,
    )
    application.add_middleware(
        CORSMiddleware,
        allow_origins=["*"],
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )
    application.include_router(router)
    return application


app = create_app()
