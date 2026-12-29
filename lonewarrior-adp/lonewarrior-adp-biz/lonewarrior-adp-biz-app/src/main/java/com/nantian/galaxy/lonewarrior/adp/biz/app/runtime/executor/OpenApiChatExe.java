package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor;

import com.alibaba.cola.dto.SingleResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query.AgentAppQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.OpenApiChatCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.RuntimeExecuteCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentStatusEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.OpenApiChatResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * 智能体对外 OpenAPI 开放网关执行器：校验已发布智能体的 API 密钥，并提供 SSE 流式与同步聚合两种调用模式。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Component
public class OpenApiChatExe {

    private static final Logger logger = LoggerFactory.getLogger(OpenApiChatExe.class);
    private static final long SYNC_TIMEOUT_SECONDS = 300L;
    private static final String TARGET_OPEN_API = "OPEN_API";
    private static final String OPEN_API_USER = "open_api";

    private final AgentAppQueryTunnel agentQueryTunnel;
    private final RuntimeDispatchExe dispatchExe;
    private final ObjectMapper objectMapper;

    public OpenApiChatExe(AgentAppQueryTunnel agentQueryTunnel,
                          RuntimeDispatchExe dispatchExe,
                          ObjectMapper objectMapper) {
        this.agentQueryTunnel = agentQueryTunnel;
        this.dispatchExe = dispatchExe;
        this.objectMapper = objectMapper;
    }

    /**
     * 校验密钥后以 SSE 流式透传智能体运行事件帧。
     *
     * @param cmd OpenAPI 对话命令
     * @param chunkConsumer 事件帧消费者
     * @param errorConsumer 异常回调
     * @param completeCallback 完成回调
     * @return 可关闭的上游订阅句柄
     */
    public AutoCloseable executeStream(OpenApiChatCmd cmd,
                                       Consumer<String> chunkConsumer,
                                       Consumer<Throwable> errorConsumer,
                                       Runnable completeCallback) {
        authenticate(cmd);
        return dispatchExe.streamAgentOrWorkflowChat(
                toRuntimeCmd(cmd), TARGET_OPEN_API, chunkConsumer, errorConsumer, completeCallback);
    }

    /**
     * 校验密钥后在服务端聚合完整事件流，以同步 JSON 返回最终结果。
     *
     * @param cmd OpenAPI 对话命令
     * @return 聚合后的对话结果
     */
    public SingleResponse<OpenApiChatResultDTO> executeSync(OpenApiChatCmd cmd) {
        authenticate(cmd);
        RuntimeExecuteCmd runtimeCmd = toRuntimeCmd(cmd);
        SyncAggregator aggregator = new SyncAggregator(runtimeCmd.getSessionId(), cmd.getAgentCode());
        // 上游 Reactor 线程逐帧回调 aggregator，当前 Tomcat 请求线程通过 CountDownLatch 阻塞等待完成或异常信号；
        // latch 的 countDown/await 建立 happens-before 关系，保证 await 返回后读取到全部聚合字段。
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        AutoCloseable handle = dispatchExe.streamAgentOrWorkflowChat(
                runtimeCmd, TARGET_OPEN_API, aggregator::accept,
                err -> {
                    errorRef.set(err);
                    latch.countDown();
                },
                latch::countDown);
        try {
            boolean finished = latch.await(SYNC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "智能体同步调用超时（超过 300 秒）");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "同步调用线程被中断", e);
        } finally {
            closeQuietly(handle);
        }
        if (errorRef.get() != null) {
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR,
                    "底层引擎调用失败: " + errorRef.get().getMessage(), errorRef.get());
        }
        return SingleResponse.of(aggregator.toResult());
    }

    private void authenticate(OpenApiChatCmd cmd) {
        AgentAppDTO agent = agentQueryTunnel.getAgentByCode(cmd.getAgentCode());
        if (agent == null) {
            throw new AdpDomainException(ErrorCodeEnum.NO_RESULT.getCode(), "智能体不存在: " + cmd.getAgentCode());
        }
        if (agent.getStatus() != AgentStatusEnum.PUBLISHED) {
            throw new AdpDomainException(ErrorCodeEnum.STATUS_ERROR.getCode(), "智能体尚未发布上线，不允许对外调用");
        }
        if (StringUtils.isBlank(agent.getApiKey()) || StringUtils.isBlank(cmd.getApiKey())
                || !constantTimeEquals(agent.getApiKey(), cmd.getApiKey().trim())) {
            logger.warn("OpenAPI 密钥校验失败 agentCode={}", cmd.getAgentCode());
            throw new AdpDomainException(ErrorCodeEnum.PERMISSION_ERROR.getCode(), "API 密钥无效或缺失");
        }
    }

    private boolean constantTimeEquals(String expected, String actual) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }

    private RuntimeExecuteCmd toRuntimeCmd(OpenApiChatCmd cmd) {
        RuntimeExecuteCmd runtimeCmd = new RuntimeExecuteCmd();
        runtimeCmd.setAgentCode(cmd.getAgentCode());
        runtimeCmd.setQuery(cmd.getQuery());
        runtimeCmd.setInputs(cmd.getInputs());
        runtimeCmd.setUserId(StringUtils.defaultIfBlank(cmd.getUserId(), OPEN_API_USER));
        String sessionId = StringUtils.defaultIfBlank(cmd.getSessionId(),
                "oapi_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        runtimeCmd.setSessionId(sessionId);
        return runtimeCmd;
    }

    private void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception e) {
            logger.warn("关闭 OpenAPI 上游订阅句柄失败", e);
        }
    }

    /**
     * 单次同步调用的事件帧聚合器（仅由上游 Reactor 单一订阅线程顺序写入）。
     */
    private final class SyncAggregator {

        private final StringBuilder answerBuilder = new StringBuilder();
        private final StringBuilder thinkingBuilder = new StringBuilder();
        private final List<Map<String, Object>> toolCalls = new ArrayList<>();
        private final List<Map<String, Object>> artifacts = new ArrayList<>();
        private final String sessionId;
        private final String agentCode;
        private String runId;
        private String engineNodeId;
        private Long durationMs;
        private Integer toolCallCount;
        private String finalAnswer;

        private SyncAggregator(String sessionId, String agentCode) {
            this.sessionId = sessionId;
            this.agentCode = agentCode;
        }

        private void accept(String data) {
            try {
                JsonNode root = objectMapper.readTree(data);
                String eventType = root.path("event_type").asText("");
                runId = root.path("run_id").asText(runId);
                engineNodeId = root.path("node_id").asText(engineNodeId);
                JsonNode payload = root.path("payload");
                switch (eventType) {
                    case "TEXT_DELTA":
                        answerBuilder.append(root.path("delta").asText(""));
                        break;
                    case "THINKING_DELTA":
                        thinkingBuilder.append(root.path("delta").asText(""));
                        break;
                    case "TOOL_CALL_RESULT":
                        toolCalls.add(Map.of(
                                "toolName", root.path("tool_name").asText(""),
                                "output", StringUtils.abbreviate(root.path("delta").asText(""), 2000)));
                        break;
                    case "FILE_ARTIFACT":
                        artifacts.add(objectMapper.convertValue(payload, new TypeReference<Map<String, Object>>() {
                        }));
                        break;
                    case "RUN_FINISHED":
                        durationMs = payload.path("duration_ms").asLong(0L);
                        toolCallCount = payload.path("tool_call_count").asInt(toolCalls.size());
                        finalAnswer = payload.path("final_answer").asText(payload.path("final_output").asText(""));
                        break;
                    case "RUN_ERROR":
                        answerBuilder.append("[运行异常] ").append(root.path("delta").asText(""));
                        break;
                    default:
                        break;
                }
            } catch (Exception e) {
                logger.warn("解析 OpenAPI 同步聚合事件帧失败", e);
            }
        }

        private OpenApiChatResultDTO toResult() {
            OpenApiChatResultDTO result = new OpenApiChatResultDTO();
            result.setRunId(runId);
            result.setSessionId(sessionId);
            result.setAgentCode(agentCode);
            String streamed = answerBuilder.toString();
            result.setAnswer(StringUtils.isNotBlank(finalAnswer) ? finalAnswer : streamed);
            result.setThinking(thinkingBuilder.toString());
            result.setToolCalls(toolCalls);
            result.setArtifacts(artifacts);
            result.setEngineNodeId(engineNodeId);
            result.setDurationMs(durationMs == null ? 0L : durationMs);
            result.setToolCallCount(toolCallCount == null ? toolCalls.size() : toolCallCount);
            return result;
        }
    }
}
