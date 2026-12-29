"""基于 LangGraph StateGraph 的动态可视化 DAG 工作流编译器与流式执行引擎。

将前端 VueFlow 画布配置并由 Java 管理平台下发的 JSON 工作流定义动态编译为 LangGraph 状态图，
支持 start / llm / tool / code_sandbox / condition / knowledge / end 七类核心编排节点。
"""

import asyncio
import json
import logging
import time
import uuid
from collections.abc import AsyncIterator
from typing import Any

from langgraph.graph import END, START, StateGraph

from agent_engine.config import EngineSettings
from agent_engine.graphs.agent_graph import ChunkEmitter
from agent_engine.knowledge.lightrag_service import StatelessLightRagService
from agent_engine.llm.openai_client import OpenAiCompatibleClient
from agent_engine.memory.memory_service import StatelessMemoryService
from agent_engine.plugins.api_executor import execute_api_tool
from agent_engine.sandbox.sandbox_manager import SandboxManager
from agent_engine.schemas.common import ChatMessage, LlmModelConfig, StreamChunk
from agent_engine.schemas.lightrag_kb import LightRagQueryRequest
from agent_engine.schemas.memory import MemoryQueryRequest
from agent_engine.schemas.workflow import (
    ConditionBranch,
    WorkflowDefinition,
    WorkflowGraphState,
    WorkflowNode,
    WorkflowRunRequest,
)
from agent_engine.storage.redis_bus import DistributedStreamBus

logger = logging.getLogger(__name__)


class StatelessWorkflowRunner:
    """无状态 DAG 工作流动态编译与流式运行器。"""

    def __init__(
        self,
        settings: EngineSettings,
        stream_bus: DistributedStreamBus,
        memory_service: StatelessMemoryService,
        sandbox_manager: SandboxManager,
        llm_client: OpenAiCompatibleClient,
        lightrag_service: StatelessLightRagService | None = None,
    ) -> None:
        self._settings = settings
        self._bus = stream_bus
        self._memory = memory_service
        self._sandbox = sandbox_manager
        self._llm = llm_client
        self._lightrag = lightrag_service

    async def stream_workflow(self, request: WorkflowRunRequest) -> AsyncIterator[StreamChunk]:
        """将请求中的 DAG 定义编译为 LangGraph 并流式推送每个节点的执行进度与输出。"""
        run_id = request.run_id or f"wf_{uuid.uuid4().hex[:12]}"

        # 队列用于在后台 LangGraph 工作流执行协程（生产者）与当前 HTTP SSE 流输出协程（消费者）之间传递事件帧；
        # None 为结束哨兵，确保任何异常退出都不会让消费者永久等待。
        queue: asyncio.Queue[StreamChunk | None] = asyncio.Queue()
        emitter = ChunkEmitter(
            run_id=run_id,
            session_id=request.session_id,
            node_id=self._settings.node_id,
            queue=queue,
            stream_bus=self._bus,
        )

        async def workflow_producer() -> None:
            wf_started_at = time.perf_counter()
            try:
                await emitter.emit(
                    "RUN_STARTED",
                    payload={"workflow_code": request.workflow.workflow_code, "name": request.workflow.name},
                )
                compiled = self._compile_dag(request, emitter)
                init_state = WorkflowGraphState(
                    run_id=run_id,
                    session_id=request.session_id,
                    user_id=request.user_id,
                    space_id=request.space_id,
                    workflow_code=request.workflow.workflow_code,
                    context=dict(request.inputs),
                )
                final_raw = await compiled.ainvoke(init_state)
                final_state = WorkflowGraphState.model_validate(final_raw)
                duration_ms = max(1, int((time.perf_counter() - wf_started_at) * 1000))
                node_type_by_id = {n.node_id: n.node_type for n in request.workflow.nodes}
                tool_like_count = sum(
                    1 for nid in final_state.executed_nodes if node_type_by_id.get(nid) in {"tool", "code_sandbox"}
                )
                await emitter.emit(
                    "RUN_FINISHED",
                    payload={
                        "stopped": final_state.stopped,
                        "executed_nodes": final_state.executed_nodes,
                        "tool_call_count": tool_like_count,
                        "duration_ms": duration_ms,
                        "engine_node_id": self._settings.node_id,
                        "final_output": final_state.final_output,
                        "context": final_state.context,
                    },
                )
            except Exception as exc:
                logger.exception("LangGraph 动态工作流运行异常 (run_id=%s)", run_id)
                await emitter.emit("RUN_ERROR", delta=str(exc), payload={"error": str(exc)})
            finally:
                # 生产任务退出前始终投递 None 哨兵，唤醒并结束下方消费循环。
                await queue.put(None)

        # 启动后台协程并发驱动工作流图，当前协程实时消费并逐帧写出 SSE 响应。
        producer_task = asyncio.create_task(workflow_producer())
        try:
            while True:
                item = await queue.get()
                if item is None:
                    break
                yield item
        finally:
            if not producer_task.done():
                producer_task.cancel()
            await asyncio.gather(producer_task, return_exceptions=True)

    def _compile_dag(self, request: WorkflowRunRequest, emitter: ChunkEmitter) -> Any:
        wf: WorkflowDefinition = request.workflow
        node_map: dict[str, WorkflowNode] = {n.node_id: n for n in wf.nodes}
        outgoing_map: dict[str, list[str]] = {n.node_id: [] for n in wf.nodes}
        incoming_count: dict[str, int] = {n.node_id: 0 for n in wf.nodes}

        for edge in wf.edges:
            if edge.source_node_id in outgoing_map and edge.target_node_id in node_map:
                outgoing_map[edge.source_node_id].append(edge.target_node_id)
                incoming_count[edge.target_node_id] += 1

        graph = StateGraph(WorkflowGraphState)
        for node in wf.nodes:
            graph.add_node(node.node_id, self._make_node_handler(node, request, emitter))

        # 寻找入口节点：优先取 node_type == "start"，否则取入度为 0 的首个节点
        entry_nodes = [n.node_id for n in wf.nodes if n.node_type == "start"]
        if not entry_nodes:
            entry_nodes = [nid for nid, deg in incoming_count.items() if deg == 0]
        if not entry_nodes:
            raise ValueError("工作流定义缺少入口节点 (start)")

        for entry_id in entry_nodes:
            graph.add_edge(START, entry_id)

        # 连接有向边与条件分支边
        for node in wf.nodes:
            if node.node_type == "condition":
                graph.add_conditional_edges(
                    node.node_id,
                    self._make_condition_router(node, outgoing_map[node.node_id]),
                )
                continue

            targets = outgoing_map[node.node_id]
            if not targets or node.node_type == "end":
                graph.add_edge(node.node_id, END)
            else:
                for target_id in targets:
                    graph.add_edge(node.node_id, target_id)

        return graph.compile()

    def _make_node_handler(
        self,
        node: WorkflowNode,
        request: WorkflowRunRequest,
        emitter: ChunkEmitter,
    ) -> Any:
        async def handler(state: WorkflowGraphState) -> dict[str, Any]:
            if state.stopped or await self._bus.is_stopped(state.run_id):
                return {"stopped": True}

            node_started_at = time.perf_counter()
            await emitter.emit(
                "NODE_STARTED",
                payload={"node_id": node.node_id, "node_type": node.node_type, "label": node.label or node.node_id},
            )

            ctx = dict(state.context)
            output_value: Any = None
            final_output = state.final_output

            if node.node_type == "start":
                output_value = dict(request.inputs)
                ctx.update(request.inputs)

            elif node.node_type == "llm":
                model_cfg = node.model or request.default_model
                if model_cfg is None:
                    model_cfg = LlmModelConfig(model_name="mock-chat", base_url="mock://local")
                rendered_prompt = _render_template(node.prompt_template, ctx)
                messages = [
                    ChatMessage(role="system", content=node.system_prompt),
                    ChatMessage(role="user", content=rendered_prompt),
                ]
                chunks_text: list[str] = []
                async for delta in self._llm.stream_chat(model=model_cfg, messages=messages):
                    if delta.reasoning_delta:
                        await emitter.emit("THINKING_DELTA", delta=delta.reasoning_delta)
                    if delta.content_delta:
                        await emitter.emit("TEXT_DELTA", delta=delta.content_delta)
                    if delta.final_message is not None:
                        chunks_text.append(delta.final_message.content)
                output_value = "".join(chunks_text)
                ctx[node.output_key] = output_value

            elif node.node_type == "tool":
                if node.api_tool is None:
                    raise ValueError(f"工具节点 {node.node_id} 未绑定 api_tool 定义")
                args: dict[str, Any] = {}
                if node.tool_arg_mapping:
                    for param_key, ctx_key in node.tool_arg_mapping.items():
                        if ctx_key in ctx:
                            args[param_key] = ctx[ctx_key]
                else:
                    args = dict(ctx)
                sandbox_ctx = (self._sandbox, request.workflow.workflow_code, request.user_id, request.session_id)
                output_value = await execute_api_tool(node.api_tool, args, sandbox_context=sandbox_ctx)
                ctx[node.output_key] = output_value

            elif node.node_type == "code_sandbox":
                exec_res = await self._sandbox.execute_python(
                    agent_code=request.workflow.workflow_code,
                    user_id=request.user_id,
                    session_id=request.session_id,
                    code=node.python_code,
                    env_vars={"WORKFLOW_CONTEXT_JSON": json.dumps(ctx, ensure_ascii=False)},
                )
                for f_info in exec_res.created_files:
                    await emitter.emit("FILE_ARTIFACT", payload=f_info.model_dump())
                output_value = exec_res.stdout.strip() if exec_res.exit_code == 0 else f"ERROR: {exec_res.stderr}"
                ctx[node.output_key] = output_value

            elif node.node_type == "knowledge":
                query_str = str(ctx.get("query") or ctx.get("input") or "")
                mem_res = await self._memory.query_memory(
                    MemoryQueryRequest(
                        space_id=request.space_id,
                        agent_code=request.workflow.workflow_code,
                        user_id=request.user_id,
                        query=query_str or request.workflow.name,
                        top_k=5,
                    )
                )
                snippets = [m.content for m in mem_res.semantic_memories]
                for tri in mem_res.graph_triples:
                    snippets.append(f"{tri.source_entity} -{tri.relation}-> {tri.target_entity}")
                if self._lightrag is not None and node.kb_code:
                    rag_res = await self._lightrag.query_knowledge(
                        LightRagQueryRequest(
                            space_id=request.space_id,
                            kb_codes=[node.kb_code],
                            query=query_str or request.workflow.name,
                            mode=node.lightrag_mode,
                            only_need_context=True,
                            model=node.model or request.default_model,
                        )
                    )
                    snippets.append(rag_res.answer)
                output_value = "\n".join(snippets)
                ctx[node.output_key] = output_value

            elif node.node_type == "condition":
                output_value = "condition_evaluated"

            elif node.node_type == "end":
                final_output = _render_template(node.answer_template, ctx)
                output_value = final_output
                ctx[node.output_key] = final_output
                await emitter.emit("TEXT_DELTA", delta=final_output)

            node_duration_ms = max(1, int((time.perf_counter() - node_started_at) * 1000))
            await emitter.emit(
                "NODE_FINISHED",
                payload={
                    "node_id": node.node_id,
                    "node_type": node.node_type,
                    "output_key": node.output_key,
                    "duration_ms": node_duration_ms,
                    "output_preview": str(output_value)[:500] if output_value is not None else "",
                },
            )

            return {
                "context": ctx,
                "executed_nodes": list(state.executed_nodes) + [node.node_id],
                "final_output": final_output,
            }

        return handler

    def _make_condition_router(self, node: WorkflowNode, fallback_targets: list[str]) -> Any:
        def router(state: WorkflowGraphState) -> str:
            if state.stopped:
                return END
            for branch in node.branches:
                if _evaluate_branch(branch, state.context):
                    return branch.target_node_id
            if node.default_target_node_id:
                return node.default_target_node_id
            if fallback_targets:
                return fallback_targets[0]
            return END

        return router


def _render_template(template: str, context: dict[str, Any]) -> str:
    rendered = template
    for key, val in context.items():
        rendered = rendered.replace("{" + str(key) + "}", str(val))
    return rendered


def _evaluate_branch(branch: ConditionBranch, context: dict[str, Any]) -> bool:
    actual = context.get(branch.variable_key)
    expected = branch.expected_value
    op = branch.operator.lower()

    if op == "not_empty":
        return actual is not None and str(actual).strip() != ""
    if op == "equals":
        return str(actual) == str(expected)
    if op == "not_equals":
        return str(actual) != str(expected)
    if op == "contains":
        return actual is not None and str(expected) in str(actual)
    if op == "gt":
        return float(actual or 0) > float(expected or 0)
    if op == "lt":
        return float(actual or 0) < float(expected or 0)
    return False
