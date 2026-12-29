# LoneWarrior Stateless Agent & Workflow Engine

精简版、纯无状态的 AI Agent 与可视化工作流核心能力微服务（基于 **Python 3.11+ / FastAPI / LangGraph / Pydantic v2**），向 `lonewarrior-adp` 管理平台提供底层 AI 执行能力。

## 核心特性

1. **双擎合一（LangGraph 驱动）**：
   - **自主 Agent 运行时**（`/api/v1/agent/chat/stream`）：支持 ReAct 多步推理、思考流（`THINKING_DELTA`）、多子智能体协同委派、高危工具人工审批中断与跨节点恢复（`/api/v1/runtime/approval`）。
   - **动态 DAG 工作流引擎**（`/api/v1/workflow/run/stream`）：直接将管理平台下发的 JSON DAG 编译为 `LangGraph StateGraph`，支持 `start / llm / tool / code_sandbox / condition / knowledge / end` 节点与条件路由。
2. **彻底无状态化**：
   - 短期会话上下文、人工审批断点快照（Checkpointer）统一落外部关系库（PostgreSQL / SQLite）。
   - 长期记忆统一落外部数据库语义表 + **Neo4j 知识图谱**，按 `(space_id, agent_code, user_id)` 隔离。
   - 跨实例停止（`/api/v1/runtime/stop`）与断线续传（`/api/v1/runtime/reconnect`）走外部 **Redis**。
3. **双模式安全沙箱**：
   - 支持 `docker_shared`（容器隔离 + 共享存储卷）与 `local_sticky`（受限子进程 + Nginx Sticky Session）。
   - 严格路径白名单门禁：自动将 `/workspace/...` 换算为当前用户专属沙箱目录，拦截一切 `../` 目录穿越与跨用户越权读写。

## 本地启动与测试

```bash
uv venv --python 3.12
uv pip install -e ".[dev]"
uv run pytest -v
uv run uvicorn agent_engine.main:app --host 0.0.0.0 --port 8001
```
