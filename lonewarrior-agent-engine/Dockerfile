FROM python:3.12-slim

WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends \
    curl \
    docker.io \
    && rm -rf /var/lib/apt/lists/*

COPY pyproject.toml README.md ./
COPY src ./src

RUN pip install --no-cache-dir .

EXPOSE 8001

# 容器内使用单个异步 Uvicorn 事件循环进程，避免 LightRAG 协程锁或本地内存总线在单容器内分裂；
# 生产吞吐量通过横向增加无状态容器副本 + Nginx 一致性哈希负载均衡实现。
CMD ["uvicorn", "agent_engine.main:app", "--host", "0.0.0.0", "--port", "8001"]
