package com.nantian.galaxy.lonewarrior.adp.biz.adapter.web;

import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.AgentRuntimeServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.OpenApiChatCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.OpenApiChatResultDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 面向第三方业务系统的智能体对外开放网关控制器（支持 Bearer / X-Api-Key 鉴权与同步 JSON / 流式 SSE 双模输出）。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Tag(name = "智能体对外OpenAPI开放网关")
@RestController
@RequestMapping("/open-api/agents")
public class OpenApiAgentController {

    private static final Logger logger = LoggerFactory.getLogger(OpenApiAgentController.class);
    private static final long SSE_TIMEOUT_MS = 3600_000L;
    private static final String BEARER_PREFIX = "Bearer ";

    private final AgentRuntimeServiceI runtimeService;

    public OpenApiAgentController(AgentRuntimeServiceI runtimeService) {
        this.runtimeService = runtimeService;
    }

    /**
     * 对外开放智能体同步 JSON 对话入口。
     *
     * @param agentCode 智能体唯一编码
     * @param authorization 标准 Authorization: Bearer lw-sk-... 请求头
     * @param xApiKey 备选 X-Api-Key 请求头
     * @param cmd 对话请求体
     * @return 聚合后的标准 JSON 响应
     */
    @Operation(summary = "对外OpenAPI同步JSON调用已发布智能体")
    @PostMapping(value = "/{agentCode}/chat", produces = MediaType.APPLICATION_JSON_VALUE)
    public SingleResponse<OpenApiChatResultDTO> chatSync(
            @PathVariable String agentCode,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "X-Api-Key", required = false) String xApiKey,
            @Valid @RequestBody OpenApiChatCmd cmd) {
        cmd.setAgentCode(agentCode);
        cmd.setApiKey(extractApiKey(authorization, xApiKey));
        SingleResponse<OpenApiChatResultDTO> resp = runtimeService.executeOpenApiSyncChat(cmd);
        if (!resp.isSuccess()) {
            throw new ErrorException(resolveErrorCode(resp.getErrCode()), resp.getErrMessage());
        }
        return resp;
    }

    /**
     * 对外开放智能体 SSE 流式对话入口（支持 /chat/stream 显式路径或 /chat + Accept: text/event-stream）。
     *
     * @param agentCode 智能体唯一编码
     * @param authorization 标准 Authorization: Bearer lw-sk-... 请求头
     * @param xApiKey 备选 X-Api-Key 请求头
     * @param cmd 对话请求体
     * @param servletResponse HTTP 响应对象（写入零缓冲头）
     * @return SseEmitter 实时流
     */
    @Operation(summary = "对外OpenAPI流式SSE调用已发布智能体")
    @PostMapping(
            value = {"/{agentCode}/chat/stream", "/{agentCode}/chat"},
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public SseEmitter chatStream(
            @PathVariable String agentCode,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "X-Api-Key", required = false) String xApiKey,
            @Valid @RequestBody OpenApiChatCmd cmd,
            HttpServletResponse servletResponse) {
        cmd.setAgentCode(agentCode);
        cmd.setApiKey(extractApiKey(authorization, xApiKey));
        servletResponse.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform");
        servletResponse.setHeader("X-Accel-Buffering", "no");

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<AutoCloseable> subscriptionRef = new AtomicReference<>();
        bindLifecycleCleanup(emitter, subscriptionRef);
        AutoCloseable handle = runtimeService.streamOpenApiChat(
                cmd,
                data -> sendSseChunk(emitter, subscriptionRef, data),
                emitter::completeWithError,
                emitter::complete
        );
        subscriptionRef.set(handle);
        return emitter;
    }

    private String extractApiKey(String authorization, String xApiKey) {
        if (StringUtils.isNotBlank(authorization)) {
            String trimmed = authorization.trim();
            if (StringUtils.startsWithIgnoreCase(trimmed, BEARER_PREFIX)) {
                return trimmed.substring(BEARER_PREFIX.length()).trim();
            }
            return trimmed;
        }
        return StringUtils.defaultString(xApiKey).trim();
    }

    private ErrorCodeEnum resolveErrorCode(String rawCode) {
        if (rawCode != null) {
            for (ErrorCodeEnum item : ErrorCodeEnum.values()) {
                if (item.getCode().equals(rawCode)) {
                    return item;
                }
            }
        }
        return ErrorCodeEnum.INTERFACE_ERROR;
    }

    private void bindLifecycleCleanup(SseEmitter emitter, AtomicReference<AutoCloseable> subscriptionRef) {
        Runnable cancelAction = () -> closeQuietly(subscriptionRef.getAndSet(null));
        emitter.onCompletion(cancelAction);
        emitter.onTimeout(cancelAction);
        emitter.onError(err -> cancelAction.run());
    }

    private void sendSseChunk(SseEmitter emitter,
                              AtomicReference<AutoCloseable> subscriptionRef,
                              String jsonChunk) {
        try {
            emitter.send(SseEmitter.event().data(jsonChunk));
        } catch (IOException e) {
            logger.warn("OpenAPI 调用方已关闭 SSE 连接，取消上游订阅");
            closeQuietly(subscriptionRef.getAndSet(null));
            emitter.complete();
        }
    }

    private void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception e) {
            logger.warn("关闭 OpenAPI SSE 订阅句柄失败", e);
        }
    }
}
