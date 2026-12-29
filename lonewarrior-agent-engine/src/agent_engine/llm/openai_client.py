"""轻量直白的 OpenAI 兼容协议流式客户端（支持 Qwen / DeepSeek / OpenAI / Ollama 及离线 mock://local）。"""

import json
import time
import uuid
from collections.abc import AsyncIterator
from typing import Any

import httpx
from pydantic import BaseModel, Field

from agent_engine.http_utils import create_async_http_client
from agent_engine.schemas.common import ChatMessage, LlmModelConfig, ModelPingResult, ToolCallSpec


class LlmStreamDelta(BaseModel):
    """模型单帧增量输出：可能是思考片段、正文片段，或流结束时的完整聚合消息。"""

    reasoning_delta: str | None = Field(default=None)
    content_delta: str | None = Field(default=None)
    final_message: ChatMessage | None = Field(default=None)


class OpenAiCompatibleClient:
    """无状态大模型异步调用器。"""

    async def stream_chat(
        self,
        model: LlmModelConfig,
        messages: list[ChatMessage],
        tools: list[dict[str, Any]] | None = None,
    ) -> AsyncIterator[LlmStreamDelta]:
        """以流式 SSE 调用 OpenAI `/chat/completions`，逐帧产出思考流、文本流及汇总工具调用。"""
        if model.base_url.startswith("mock://"):
            async for delta in self._stream_mock_response(messages, tools):
                yield delta
            return

        endpoint = model.base_url.rstrip("/") + "/chat/completions"
        headers = {"Content-Type": "application/json"}
        if model.api_key:
            headers["Authorization"] = f"Bearer {model.api_key}"

        payload: dict[str, Any] = {
            "model": model.model_name,
            "messages": [_to_wire_message(m) for m in messages],
            "temperature": model.temperature,
            "max_tokens": model.max_tokens,
            "stream": True,
        }
        if tools:
            payload["tools"] = tools

        reasoning_parts: list[str] = []
        content_parts: list[str] = []
        tool_accumulators: dict[int, dict[str, Any]] = {}

        async with create_async_http_client(
            endpoint,
            timeout=httpx.Timeout(120.0, connect=30.0),
        ) as client:
            async with client.stream("POST", endpoint, headers=headers, json=payload) as resp:
                if resp.status_code >= 400:
                    err_body = (await resp.aread()).decode("utf-8", errors="replace")
                    raise RuntimeError(f"LLM 接口返回 HTTP {resp.status_code}: {err_body[:1000]}")

                async for raw_line in resp.aiter_lines():
                    line = raw_line.strip()
                    if not line or not line.startswith("data:"):
                        continue
                    data_str = line.removeprefix("data:").strip()
                    if data_str == "[DONE]":
                        break

                    packet = json.loads(data_str)
                    choices = packet.get("choices") or []
                    if not choices:
                        continue
                    delta_obj = choices[0].get("delta") or {}

                    reasoning_piece = delta_obj.get("reasoning_content")
                    if reasoning_piece:
                        reasoning_parts.append(reasoning_piece)
                        yield LlmStreamDelta(reasoning_delta=reasoning_piece)

                    content_piece = delta_obj.get("content")
                    if content_piece:
                        content_parts.append(content_piece)
                        yield LlmStreamDelta(content_delta=content_piece)

                    for tc_delta in delta_obj.get("tool_calls") or []:
                        idx = int(tc_delta.get("index", 0))
                        slot = tool_accumulators.setdefault(
                            idx,
                            {"id": "", "name": "", "arguments": "", "extra_content": None},
                        )
                        if tc_delta.get("id"):
                            slot["id"] = tc_delta["id"]
                        if tc_delta.get("extra_content"):
                            slot["extra_content"] = tc_delta["extra_content"]
                        fn_part = tc_delta.get("function") or {}
                        if fn_part.get("name"):
                            slot["name"] += fn_part["name"]
                        if fn_part.get("arguments"):
                            slot["arguments"] += fn_part["arguments"]

        parsed_tool_calls: list[ToolCallSpec] = []
        for idx in sorted(tool_accumulators.keys()):
            slot = tool_accumulators[idx]
            raw_args = str(slot["arguments"]).strip()
            args_dict = json.loads(raw_args) if raw_args else {}
            parsed_tool_calls.append(
                ToolCallSpec(
                    call_id=str(slot["id"]) or f"call_{uuid.uuid4().hex[:10]}",
                    tool_name=str(slot["name"]),
                    arguments=args_dict,
                    extra_content=slot["extra_content"],
                )
            )

        yield LlmStreamDelta(
            final_message=ChatMessage(
                role="assistant",
                content="".join(content_parts),
                reasoning_content="".join(reasoning_parts) or None,
                tool_calls=parsed_tool_calls,
            )
        )

    async def complete(
        self,
        model: LlmModelConfig,
        messages: list[ChatMessage],
    ) -> ChatMessage:
        """非流式便捷封装：消费完 stream_chat 返回最终完整 ChatMessage（对跨境代理瞬时连接超时自动重试一次）。"""
        for attempt in range(2):
            try:
                final_msg = ChatMessage(role="assistant", content="")
                async for delta in self.stream_chat(model=model, messages=messages):
                    if delta.final_message is not None:
                        final_msg = delta.final_message
                return final_msg
            except (httpx.ConnectTimeout, httpx.ConnectError):
                if attempt == 1:
                    raise
        return ChatMessage(role="assistant", content="")

    async def ping_model(
        self,
        model: LlmModelConfig,
        prompt: str,
        node_id: str,
    ) -> ModelPingResult:
        """发送极简短消息探测大模型端点连通性与端到端往返耗时。"""
        started_at = time.perf_counter()
        ping_cfg = model.model_copy(update={"max_tokens": min(max(model.max_tokens, 128), 256)})
        messages = [ChatMessage(role="user", content=prompt)]
        try:
            reply = await self.complete(model=ping_cfg, messages=messages)
            latency_ms = max(1, int((time.perf_counter() - started_at) * 1000))
            preview = (reply.content or reply.reasoning_content or "OK").strip()[:160]
            return ModelPingResult(
                reachable=True,
                model_name=model.model_name,
                latency_ms=latency_ms,
                reply_preview=preview,
                node_id=node_id,
            )
        except Exception as exc:
            latency_ms = max(1, int((time.perf_counter() - started_at) * 1000))
            return ModelPingResult(
                reachable=False,
                model_name=model.model_name,
                latency_ms=latency_ms,
                error=str(exc)[:500],
                node_id=node_id,
            )

    async def _stream_mock_response(
        self,
        messages: list[ChatMessage],
        tools: list[dict[str, Any]] | None,
    ) -> AsyncIterator[LlmStreamDelta]:
        """内置确定性离线驱动（`base_url="mock://local"`），供本地无 Key 联调与自动化测试使用。

        约定：
        - 若最后一条是 user 消息且包含 `[RUN_PYTHON: <代码>]` 且已挂载 `sandbox_execute_python`，自动触发一次沙箱工具调用；
        - 若最后一条是 user 消息且包含 `[CALL_TOOL: <tool_name> <json_args>]`，自动触发对应工具调用；
        - 工具返回后再次进入模型时，自动汇总工具结果并流式输出思考过程与最终答复。
        """
        last_msg = messages[-1]
        available_names = {t["function"]["name"] for t in (tools or [])}

        if last_msg.role == "user":
            text = last_msg.content
            if "[RUN_PYTHON:" in text and "sandbox_execute_python" in available_names:
                code_part = text.split("[RUN_PYTHON:", 1)[1].rsplit("]", 1)[0].strip()
                yield LlmStreamDelta(reasoning_delta="正在准备调用沙箱执行用户指定的 Python 脚本...")
                tc = ToolCallSpec(
                    call_id=f"call_{uuid.uuid4().hex[:8]}",
                    tool_name="sandbox_execute_python",
                    arguments={"code": code_part},
                )
                yield LlmStreamDelta(
                    final_message=ChatMessage(
                        role="assistant",
                        content="",
                        reasoning_content="正在准备调用沙箱执行用户指定的 Python 脚本...",
                        tool_calls=[tc],
                    )
                )
                return

            if "[CALL_TOOL:" in text:
                spec_body = text.split("[CALL_TOOL:", 1)[1].rsplit("]", 1)[0].strip()
                parts = spec_body.split(" ", 1)
                t_name = parts[0].strip()
                t_args = json.loads(parts[1]) if len(parts) > 1 else {}
                if t_name in available_names:
                    yield LlmStreamDelta(reasoning_delta=f"识别到工具调用需求，准备执行 {t_name}...")
                    tc = ToolCallSpec(call_id=f"call_{uuid.uuid4().hex[:8]}", tool_name=t_name, arguments=t_args)
                    yield LlmStreamDelta(
                        final_message=ChatMessage(
                            role="assistant",
                            content="",
                            reasoning_content=f"识别到工具调用需求，准备执行 {t_name}...",
                            tool_calls=[tc],
                        )
                    )
                    return

        reasoning = "已结合会话上下文与外部记忆完成分析。"
        yield LlmStreamDelta(reasoning_delta=reasoning)

        if last_msg.role == "tool":
            reply_text = f"工具执行已完成，返回摘要：{last_msg.content[:300]}"
        else:
            system_hint = messages[0].content[:120] if messages and messages[0].role == "system" else ""
            reply_text = f"【LoneWarrior Engine 响应】已处理请求：{last_msg.content}"
            if "相关长期记忆" in system_hint or "相关长期记忆" in (messages[0].content if messages else ""):
                reply_text += "（已融合外部长期记忆上下文）"

        # 模拟逐块流式输出体验
        step = max(1, len(reply_text) // 3)
        for idx in range(0, len(reply_text), step):
            yield LlmStreamDelta(content_delta=reply_text[idx : idx + step])

        yield LlmStreamDelta(
            final_message=ChatMessage(
                role="assistant",
                content=reply_text,
                reasoning_content=reasoning,
            )
        )


def _to_wire_message(msg: ChatMessage) -> dict[str, Any]:
    wire: dict[str, Any] = {"role": msg.role, "content": msg.content}
    if msg.tool_calls:
        wire_calls: list[dict[str, Any]] = []
        for tc in msg.tool_calls:
            item: dict[str, Any] = {
                "id": tc.call_id,
                "type": "function",
                "function": {
                    "name": tc.tool_name,
                    "arguments": json.dumps(tc.arguments, ensure_ascii=False),
                },
            }
            if tc.extra_content:
                item["extra_content"] = tc.extra_content
            wire_calls.append(item)
        wire["tool_calls"] = wire_calls
    if msg.tool_call_id:
        wire["tool_call_id"] = msg.tool_call_id
    if msg.name:
        wire["name"] = msg.name
    return wire
