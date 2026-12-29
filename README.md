# TheLoneWarrior — 无状态分布式 AI 开发平台与 LangGraph + LightRAG 核心引擎

本项目将企业级 AI 开发平台重构为 **管理展示门户（Vue 3 + Java COLA 4.0）** 与 **无状态核心 AI 能力微服务（Python FastAPI + LangGraph + LightRAG）** 两大完全解耦的开源工程，并通过 **Nginx 一致性哈希粘性网关（Sticky Session + SSE 零缓冲）** 实现水平扩展与高可用负载均衡。

---

## 一、目录结构

```text
TheLoneWarrior/
├── deploy/
│   ├── nginx/nginx.conf                 # 按 session_id/user_id 一致性哈希 Sticky Session + SSE 零缓冲负载均衡模板
│   ├── docker-compose.infra.yml         # 外部无状态存储底座：PostgreSQL + Redis + Neo4j
│   └── docker-compose.cluster.yml       # Nginx + Java 管理平台 + 多副本无状态 Python 引擎集群编排
├── lonewarrior-adp/                     # 项目一：AI 开发管理与展示平台（纯开源依赖，严格遵循 COLA 4.0 架构规范）
│   ├── lonewarrior-adp-dependencies/    # Maven 版本统一收口管理
│   ├── lonewarrior-adp-biz/             # client / domain / app / infrastructure / adapter / start 六层分离
│   ├── lonewarrior-adp-web-server/      # tomcat (标准环境) 与 tongweb (信创环境) 容器隔离模块
│   └── lonewarrior-adp-fe/              # Vue 3 + TypeScript + Vite + Pinia + Ant Design Vue 前端门户
└── lonewarrior-agent-engine/            # 项目二：精简无状态 AI Agent / DAG 工作流 / 沙箱 / LightRAG 微服务（无前端）
    ├── src/agent_engine/
    │   ├── graphs/                      # LangGraph 自主 ReAct/Multi-Agent 图 + 动态 DAG 工作流编译器
    │   ├── knowledge/                   # 官方 lightrag-hku 框架无状态封装（naive/local/global/hybrid/mix 五模式）
    │   ├── memory/                      # 外部 DB + Neo4j 双路长期记忆与短期会话持久化
    │   ├── sandbox/                     # Docker 容器隔离+共享存储 / 受限本地工作区+Sticky Session，严格防越界门禁
    │   ├── plugins/                     # API 复杂嵌套参数映射(Path/Query/Header/Body)、MCP 客户端、Skill 挂载
    │   └── storage/                     # SQLAlchemy 异步外部库、Neo4j 图客户端、Redis 跨节点流式重连与停止总线
    └── tests/                           # 全链路 pytest 自动化测试套件
```

---

## 二、快速本地启动指南

### 1. 启动无状态 Python AI 能力微服务（`lonewarrior-agent-engine`）

```bash
cd lonewarrior-agent-engine
uv venv --python 3.12
uv pip install -e ".[dev]"
uv run pytest -v

# 启动单节点（或多端口多实例挂载同一 ENGINE_SHARED_STORAGE_ROOT 配合 Nginx 负载均衡）
uv run uvicorn agent_engine.main:app --host 0.0.0.0 --port 8001
```

### 2. 启动 Java COLA 管理平台后端（`lonewarrior-adp`）

```bash
cd lonewarrior-adp
mvn -B test
mvn -pl lonewarrior-adp-biz/lonewarrior-adp-biz-start spring-boot:run
```

### 3. 启动 Vue 3 前端管理工作台（`lonewarrior-adp-fe`）

```bash
cd lonewarrior-adp/lonewarrior-adp-fe
npm install
npm run dev
```

浏览器访问 `http://127.0.0.1:5173`（或经 Nginx 网关 `http://127.0.0.1:8088`）即可使用完整平台。
