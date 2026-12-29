"""基于官方 lightrag-hku 框架的无状态知识库构建与多模式（naive/local/global/hybrid/mix）检索服务。

设计要点：
1. 存储无状态化：所有知识库工作区的 KV、Vector、Graph 与 DocStatus 统一落在 `shared_storage_root/lightrag/`
   共享存储卷（或外部 Neo4j 图数据库），任意无状态 Python 引擎节点均可按 `(space_id, kb_code)` 即时挂载同一份索引。
2. 请求级动态模型上下文：利用 `ContextVar` 在单次异步调用链内传递 Java 管理平台下发的 `LlmModelConfig`，
   避免不同租户或并发请求之间串用模型凭证；无外部 API Key 时自动回退到符合 LightRAG 协议的确定性抽取/生成函数。
"""

import asyncio
import contextvars
import json
import logging
import os
import re
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any

import numpy as np
from lightrag import LightRAG, QueryParam
from lightrag.kg.shared_storage import initialize_pipeline_status
from lightrag.utils import EmbeddingFunc, Tokenizer

from agent_engine.config import EngineSettings
from agent_engine.llm.openai_client import OpenAiCompatibleClient
from agent_engine.memory.memory_service import build_deterministic_embedding, extract_keywords
from agent_engine.schemas.common import ChatMessage, LlmModelConfig
from agent_engine.schemas.lightrag_kb import (
    SUPPORTED_LIGHTRAG_MODES,
    LightRagGraphEdge,
    LightRagGraphNode,
    LightRagGraphSnapshot,
    LightRagInsertRequest,
    LightRagInsertResult,
    LightRagQueryRequest,
    LightRagQueryResult,
    LightRagWorkspaceItem,
)

logger = logging.getLogger(__name__)

EMBEDDING_DIM = 64
TUPLE_DELIMITER = "<|#|>"
COMPLETION_DELIMITER = "<|COMPLETE|>"

# 当前协程调用链绑定的动态大模型配置，确保并发请求各自独立使用自己的模型参数而不污染全局状态。
_ACTIVE_MODEL_VAR: contextvars.ContextVar[LlmModelConfig | None] = contextvars.ContextVar(
    "lightrag_active_model",
    default=None,
)

ENTITY_TOKEN_PATTERN = re.compile(r"[\u4e00-\u9fff]{2,12}|[A-Za-z][A-Za-z0-9_-]{2,24}")
SENTENCE_SPLIT_PATTERN = re.compile(r"[。！？；\n.!?]+")


class _Utf8ByteTokenizer:
    """轻量离线分词器：直接按 UTF-8 字节编码，避免内网或离线环境下 tiktoken 联网拉取词表失败。"""

    def encode(self, content: str) -> list[int]:
        return list(content.encode("utf-8"))

    def decode(self, tokens: list[int]) -> str:
        return bytes(tokens).decode("utf-8", errors="replace")


class StatelessLightRagService:
    """无状态 LightRAG 框架封装门面。"""

    def __init__(self, settings: EngineSettings, llm_client: OpenAiCompatibleClient) -> None:
        self._settings = settings
        self._llm = llm_client
        self._base_dir = Path(settings.shared_storage_root) / "lightrag"
        self._base_dir.mkdir(parents=True, exist_ok=True)

        # 实例缓存与细粒度异步锁映射：
        # _registry_lock 仅保护 _workspace_locks 与 _instances 字典本身的并发读写；
        # 每个 workspace 拥有独立的 asyncio.Lock，使不同知识库可并行入库，同一知识库的初始化与写入严格串行化。
        self._registry_lock = asyncio.Lock()
        self._workspace_locks: dict[str, asyncio.Lock] = {}
        self._instances: dict[str, LightRAG] = {}

        if settings.neo4j_uri:
            os.environ.setdefault("NEO4J_URI", settings.neo4j_uri)
            os.environ.setdefault("NEO4J_USERNAME", settings.neo4j_user)
            os.environ.setdefault("NEO4J_PASSWORD", settings.neo4j_password)

    async def insert_document(self, req: LightRagInsertRequest) -> LightRagInsertResult:
        """将单篇文档写入指定 `(space_id, kb_code)` 的 LightRAG 工作区，构建文本块向量与实体关系图谱。"""
        workspace = _build_workspace_id(req.space_id, req.kb_code)
        ws_lock = await self._get_workspace_lock(workspace)

        # 同一知识库工作区的存储初始化与增量图谱合并涉及共享 JSON/Graph 状态读写，加协程锁保证并发写安全。
        async with ws_lock:
            rag = await self._get_or_init_rag(workspace)
            formatted_doc = f"【标题】{req.title}\n{req.content}"
            token = _ACTIVE_MODEL_VAR.set(req.model)
            try:
                if req.doc_id:
                    await rag.ainsert(formatted_doc, ids=[req.doc_id], file_paths=[req.title])
                else:
                    await rag.ainsert(formatted_doc, file_paths=[req.title])
            finally:
                _ACTIVE_MODEL_VAR.reset(token)

        return LightRagInsertResult(
            space_id=req.space_id,
            kb_code=req.kb_code,
            workspace=workspace,
            title=req.title,
            char_length=len(req.content),
            status="INDEXED",
            node_id=self._settings.node_id,
        )

    async def query_knowledge(self, req: LightRagQueryRequest) -> LightRagQueryResult:
        """使用 LightRAG 框架执行多模式（naive / local / global / hybrid / mix）知识检索。"""
        normalized_mode = req.mode.lower().strip()
        if normalized_mode not in SUPPORTED_LIGHTRAG_MODES:
            raise ValueError(f"不支持的 LightRAG 检索模式: {req.mode}，可选: {', '.join(SUPPORTED_LIGHTRAG_MODES)}")

        target_kb_codes = [code.strip() for code in req.kb_codes if code.strip()]
        if not target_kb_codes:
            discovered = self.list_workspaces(req.space_id)
            target_kb_codes = [item.kb_code for item in discovered]

        if not target_kb_codes:
            return LightRagQueryResult(
                space_id=req.space_id,
                kb_codes=[],
                mode=normalized_mode,
                query=req.query,
                answer="当前空间下尚未构建任何 LightRAG 知识库索引，请先上传或入库文档。",
                node_id=self._settings.node_id,
            )

        # 多个目标知识库之间相互独立，启动并发检索协程后通过 asyncio.gather 一次性汇总多库召回结果。
        query_tasks = [
            self._query_single_kb(
                space_id=req.space_id,
                kb_code=kb_code,
                query=req.query,
                mode=normalized_mode,
                top_k=req.top_k,
                chunk_top_k=req.chunk_top_k,
                only_need_context=req.only_need_context,
                response_type=req.response_type,
                model=req.model,
            )
            for kb_code in target_kb_codes
        ]
        kb_answers = await asyncio.gather(*query_tasks)

        merged_sections: list[str] = []
        for kb_code, ans in zip(target_kb_codes, kb_answers, strict=True):
            cleaned = ans.strip()
            if cleaned:
                if len(target_kb_codes) > 1:
                    merged_sections.append(f"### 知识库 [{kb_code}] ({normalized_mode})\n{cleaned}")
                else:
                    merged_sections.append(cleaned)

        final_answer = "\n\n".join(merged_sections) if merged_sections else "未检索到匹配的图谱或文本片段。"
        return LightRagQueryResult(
            space_id=req.space_id,
            kb_codes=target_kb_codes,
            mode=normalized_mode,
            query=req.query,
            answer=final_answer,
            node_id=self._settings.node_id,
        )

    def list_workspaces(self, space_id: str) -> list[LightRagWorkspaceItem]:
        """扫描共享存储根目录，返回当前空间下已落盘的全部 LightRAG 知识库工作区。"""
        prefix = f"{_sanitize_segment(space_id)}__"
        items: list[LightRagWorkspaceItem] = []

        if not self._base_dir.exists():
            return items

        for entry in sorted(self._base_dir.iterdir()):
            if not entry.is_dir() or not entry.name.startswith(prefix):
                continue
            kb_code = entry.name[len(prefix) :]
            files = sorted(f.name for f in entry.rglob("*") if f.is_file())
            if not files:
                continue
            items.append(
                LightRagWorkspaceItem(
                    space_id=space_id,
                    kb_code=kb_code,
                    workspace=entry.name,
                    storage_files=files[:20],
                )
            )
        return items

    async def export_graph_snapshot(
        self,
        space_id: str,
        kb_code: str,
        max_nodes: int = 80,
    ) -> LightRagGraphSnapshot:
        """导出指定知识库工作区的 LightRAG 实体关系图谱拓扑（供管理平台前端可视化渲染）。"""
        workspace = _build_workspace_id(space_id, kb_code)
        ws_dir = self._base_dir / workspace
        graphml_path = _locate_workspace_graphml(ws_dir, workspace)
        if graphml_path is None:
            return LightRagGraphSnapshot(
                space_id=space_id,
                kb_code=kb_code,
                node_id=self._settings.node_id,
            )

        # GraphML XML 读取与图度数排序属于磁盘 I/O + CPU 同步解析操作，放到默认线程池执行，避免卡住主事件循环。
        total_nodes, total_edges, nodes, edges = await asyncio.to_thread(
            _parse_graphml_snapshot,
            graphml_path,
            max_nodes,
        )
        return LightRagGraphSnapshot(
            space_id=space_id,
            kb_code=kb_code,
            total_nodes=total_nodes,
            total_edges=total_edges,
            nodes=nodes,
            edges=edges,
            node_id=self._settings.node_id,
        )

    async def shutdown(self) -> None:
        """服务关闭时刷盘并释放所有已打开的 LightRAG 存储实例。"""
        async with self._registry_lock:
            instances = list(self._instances.values())
            self._instances.clear()

        for rag in instances:
            await rag.finalize_storages()

    async def _query_single_kb(
        self,
        space_id: str,
        kb_code: str,
        query: str,
        mode: str,
        top_k: int,
        chunk_top_k: int,
        only_need_context: bool,
        response_type: str,
        model: LlmModelConfig | None,
    ) -> str:
        workspace = _build_workspace_id(space_id, kb_code)
        ws_dir = self._base_dir / workspace
        if not ws_dir.exists():
            return f"知识库 [{kb_code}] 尚未构建索引。"

        ws_lock = await self._get_workspace_lock(workspace)
        async with ws_lock:
            rag = await self._get_or_init_rag(workspace)

        param = QueryParam(
            mode=mode,  # type: ignore[arg-type]
            only_need_context=only_need_context,
            response_type=response_type,
            top_k=top_k,
            chunk_top_k=chunk_top_k,
            enable_rerank=False,
        )
        token = _ACTIVE_MODEL_VAR.set(model)
        try:
            result = await rag.aquery(query, param=param)
        finally:
            _ACTIVE_MODEL_VAR.reset(token)

        if isinstance(result, str):
            return result
        return str(result)

    async def _get_workspace_lock(self, workspace: str) -> asyncio.Lock:
        # 短暂持有注册表锁，确保同一个 workspace 字符串全局只创建一把专属协程锁。
        async with self._registry_lock:
            lock = self._workspace_locks.get(workspace)
            if lock is None:
                lock = asyncio.Lock()
                self._workspace_locks[workspace] = lock
            return lock

    async def _get_or_init_rag(self, workspace: str) -> LightRAG:
        """获取或按需初始化指定工作区的 LightRAG 实例（调用方需已持有该 workspace 的专属锁）。"""
        existing = self._instances.get(workspace)
        if existing is not None:
            return existing

        ws_dir = self._base_dir / workspace
        ws_dir.mkdir(parents=True, exist_ok=True)

        embedding_func = EmbeddingFunc(
            embedding_dim=EMBEDDING_DIM,
            max_token_size=8192,
            model_name="lw-deterministic-hash-v1",
            func=_compute_embeddings,
        )

        rag = LightRAG(
            working_dir=str(ws_dir),
            workspace=workspace,
            llm_model_func=_standalone_lightrag_llm_complete,
            llm_model_name="lonewarrior-dynamic-llm",
            embedding_func=embedding_func,
            tokenizer=Tokenizer("lw-utf8-byte", _Utf8ByteTokenizer()),
            chunk_token_size=600,
            chunk_overlap_token_size=80,
            entity_extract_max_gleaning=0,
            enable_llm_cache=False,
            enable_llm_cache_for_entity_extract=False,
        )
        await rag.initialize_storages()
        await initialize_pipeline_status()
        self._instances[workspace] = rag
        return rag


async def _standalone_lightrag_llm_complete(
    prompt: str,
    system_prompt: str | None = None,
    history_messages: list[dict[str, Any]] | None = None,
    keyword_extraction: bool = False,
    **_: Any,
) -> str:
    """模块级无状态 LLM 适配函数（供 LightRAG global_config deepcopy 安全引用，不捕获包含锁的服务实例）。"""
    active_model = _ACTIVE_MODEL_VAR.get()
    if active_model is not None and not active_model.base_url.startswith("mock://"):
        messages: list[ChatMessage] = []
        if system_prompt:
            messages.append(ChatMessage(role="system", content=system_prompt))
        for item in history_messages or []:
            role = str(item.get("role", "user"))
            content = str(item.get("content", ""))
            if content:
                messages.append(ChatMessage(role=role, content=content))
        messages.append(ChatMessage(role="user", content=prompt))
        reply = await OpenAiCompatibleClient().complete(model=active_model, messages=messages)
        return reply.content

    return _offline_lightrag_completion(
        prompt=prompt,
        system_prompt=system_prompt or "",
        keyword_extraction=keyword_extraction,
    )


async def _compute_embeddings(texts: list[str]) -> np.ndarray:
    """将文本批次转换为 `float32` 归一化向量矩阵，供 LightRAG NanoVectorDB 索引与余弦检索使用。"""
    rows = [build_deterministic_embedding(text, dim=EMBEDDING_DIM) for text in texts]
    return np.array(rows, dtype=np.float32)


def _offline_lightrag_completion(prompt: str, system_prompt: str, keyword_extraction: bool) -> str:
    """内置离线确定性适配器：零外部 API Key 时也能驱动 LightRAG 完整构建知识图谱并完成五种模式检索。"""
    combined = f"{system_prompt}\n{prompt}"

    # 1. 查询阶段的高阶/低阶关键词提取（JSON 格式）
    if keyword_extraction or "high_level_keywords" in combined:
        query_part = prompt
        if "Query:" in prompt:
            query_part = prompt.rsplit("Query:", 1)[-1]
        kws = extract_keywords(query_part, max_count=8)
        if not kws and query_part.strip():
            kws = [query_part.strip()[:24]]
        return json.dumps(
            {"high_level_keywords": kws[:4], "low_level_keywords": kws},
            ensure_ascii=False,
        )

    # 2. 入库阶段的实体与关系三元组抽取（LightRAG 1.5 `<|#|>` 分隔符协议）
    if TUPLE_DELIMITER in combined or "entity_types" in combined.lower() or "Real Data" in prompt:
        raw_text = prompt
        for marker in ("---Input Text---", "<Input Text>", "Input Text:", "Text:", "input_text:"):
            if marker in raw_text:
                raw_text = raw_text.rsplit(marker, 1)[-1]
                break
        for tail_marker in ("---Output---", "Output:"):
            if tail_marker in raw_text:
                raw_text = raw_text.split(tail_marker, 1)[0]
        return _extract_lightrag_tuples(raw_text)

    # 3. 检索总结阶段：lightrag-hku 将召回的知识图谱实体、关系与文本块注入在 system_prompt 的 ---Context--- 之后
    context_section = ""
    if "---Context---" in system_prompt:
        context_section = system_prompt.split("---Context---", 1)[1].strip()
    elif "---Context---" in prompt:
        context_section = prompt.split("---Context---", 1)[1].strip()
    else:
        context_section = system_prompt.strip() or prompt.strip()

    if len(context_section) > 1600:
        context_section = context_section[:1600] + "\n...(已截断更多召回上下文)"
    query_line = prompt.strip().splitlines()[-1] if prompt.strip() else ""
    return (
        f"【LightRAG 知识图谱检索结论】\n"
        f"- 检索问题：{query_line}\n"
        f"- 召回图谱实体/关系与文档切片：\n{context_section}"
    )


def _extract_lightrag_tuples(raw_text: str) -> str:
    """从文档片段中启发式提取实体与共现关系，严格输出 LightRAG `<|#|>` 元组与 `<|COMPLETE|>` 结束符。"""
    cleaned = raw_text.replace("</Input Text>", "").strip()
    lines: list[str] = []
    seen_entities: list[str] = []

    for token in ENTITY_TOKEN_PATTERN.findall(cleaned):
        word = token.strip()
        if len(word) < 2 or word.lower() in {"entity", "relation", "output", "input", "text", "title"}:
            continue
        if word not in seen_entities:
            seen_entities.append(word)
        if len(seen_entities) >= 10:
            break

    for entity_name in seen_entities:
        desc = f"文档核心概念或实体：{entity_name}"
        lines.append(f"entity{TUPLE_DELIMITER}{entity_name}{TUPLE_DELIMITER}concept{TUPLE_DELIMITER}{desc}")

    for sentence in SENTENCE_SPLIT_PATTERN.split(cleaned):
        s_clean = sentence.strip()
        if not s_clean:
            continue
        present = [ent for ent in seen_entities if ent in s_clean]
        for idx in range(len(present) - 1):
            src = present[idx]
            dst = present[idx + 1]
            rel_desc = s_clean[:120]
            lines.append(
                f"relation{TUPLE_DELIMITER}{src}{TUPLE_DELIMITER}{dst}"
                f"{TUPLE_DELIMITER}关联协同{TUPLE_DELIMITER}{rel_desc}"
            )

    lines.append(COMPLETION_DELIMITER)
    return "\n".join(lines)


def _sanitize_segment(raw: str) -> str:
    safe = re.sub(r"[^A-Za-z0-9_-]", "_", raw.strip())
    return safe or "default"


def _build_workspace_id(space_id: str, kb_code: str) -> str:
    return f"{_sanitize_segment(space_id)}__{_sanitize_segment(kb_code)}"


def _locate_workspace_graphml(ws_dir: Path, workspace: str) -> Path | None:
    """定位 LightRAG 在工作区目录下生成的 GraphML 图谱文件。"""
    if not ws_dir.is_dir():
        return None
    nested = ws_dir / workspace / "graph_chunk_entity_relation.graphml"
    if nested.is_file():
        return nested
    direct = ws_dir / "graph_chunk_entity_relation.graphml"
    if direct.is_file():
        return direct
    for candidate in sorted(ws_dir.rglob("*.graphml")):
        if candidate.is_file():
            return candidate
    return None


def _parse_graphml_snapshot(
    graphml_path: Path,
    max_nodes: int,
) -> tuple[int, int, list[LightRagGraphNode], list[LightRagGraphEdge]]:
    """解析 LightRAG GraphML XML 文件并按节点连接度数提取核心实体关系子图。"""
    tree = ET.parse(graphml_path)
    root = tree.getroot()
    ns = {"g": "http://graphml.graphdrawing.org/xmlns"}

    node_key_map: dict[str, str] = {}
    edge_key_map: dict[str, str] = {}
    for key_elem in root.findall("g:key", ns):
        key_id = key_elem.attrib.get("id", "")
        attr_name = key_elem.attrib.get("attr.name", "")
        target_domain = key_elem.attrib.get("for", "")
        if target_domain == "node":
            node_key_map[key_id] = attr_name
        elif target_domain == "edge":
            edge_key_map[key_id] = attr_name

    graph_elem = root.find("g:graph", ns)
    if graph_elem is None:
        return 0, 0, [], []

    raw_nodes: dict[str, dict[str, str]] = {}
    degree_counter: dict[str, int] = {}
    for node_elem in graph_elem.findall("g:node", ns):
        node_id = node_elem.attrib.get("id", "").strip()
        if not node_id:
            continue
        attrs: dict[str, str] = {}
        for data_elem in node_elem.findall("g:data", ns):
            attr_key = node_key_map.get(data_elem.attrib.get("key", ""), "")
            if attr_key and data_elem.text:
                attrs[attr_key] = data_elem.text.strip()
        raw_nodes[node_id] = attrs
        degree_counter[node_id] = 0

    all_edges: list[LightRagGraphEdge] = []
    for edge_elem in graph_elem.findall("g:edge", ns):
        src = edge_elem.attrib.get("source", "").strip()
        dst = edge_elem.attrib.get("target", "").strip()
        if not src or not dst:
            continue
        attrs = {}
        for data_elem in edge_elem.findall("g:data", ns):
            attr_key = edge_key_map.get(data_elem.attrib.get("key", ""), "")
            if attr_key and data_elem.text:
                attrs[attr_key] = data_elem.text.strip()
        weight_str = attrs.get("weight", "1.0")
        weight_val = float(weight_str) if weight_str else 1.0
        all_edges.append(
            LightRagGraphEdge(
                source=src,
                target=dst,
                weight=weight_val,
                keywords=attrs.get("keywords", "")[:120],
                description=attrs.get("description", "")[:300],
            )
        )
        degree_counter[src] = degree_counter.get(src, 0) + 1
        degree_counter[dst] = degree_counter.get(dst, 0) + 1

    sorted_ids = sorted(raw_nodes.keys(), key=lambda nid: (-degree_counter.get(nid, 0), nid))
    selected_ids = set(sorted_ids[:max_nodes])

    nodes: list[LightRagGraphNode] = []
    for nid in sorted_ids[:max_nodes]:
        meta = raw_nodes[nid]
        nodes.append(
            LightRagGraphNode(
                entity_id=nid,
                entity_type=meta.get("entity_type", "concept") or "concept",
                description=meta.get("description", "")[:400],
                source_title=meta.get("file_path", ""),
                degree=degree_counter.get(nid, 0),
            )
        )

    filtered_edges: list[LightRagGraphEdge] = []
    for edge in all_edges:
        if edge.source in selected_ids and edge.target in selected_ids:
            filtered_edges.append(edge)

    return len(raw_nodes), len(all_edges), nodes, filtered_edges
