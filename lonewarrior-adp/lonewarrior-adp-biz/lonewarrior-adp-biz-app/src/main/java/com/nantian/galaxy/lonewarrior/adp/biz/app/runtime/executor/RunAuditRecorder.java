package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.RunRecordGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.model.RunRecordEntity;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

/**
 * 运行审计记录器：包装上游 SSE 事件帧消费者，在监听到 RUN_FINISHED / RUN_ERROR 终止帧时自动落库遥测审计记录。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Component
public class RunAuditRecorder {

    private static final Logger logger = LoggerFactory.getLogger(RunAuditRecorder.class);
    private static final String EVENT_FINISHED = "RUN_FINISHED";
    private static final String EVENT_ERROR = "RUN_ERROR";
    private static final String EVENT_APPROVAL = "APPROVAL_REQUIRED";

    private final RunRecordGateway runRecordGateway;
    private final ObjectMapper objectMapper;

    public RunAuditRecorder(RunRecordGateway runRecordGateway, ObjectMapper objectMapper) {
        this.runRecordGateway = runRecordGateway;
        this.objectMapper = objectMapper;
    }

    /**
     * 包装原始事件帧消费者，先原样转发事件再旁路解析终止帧落库。
     *
     * @param template 预填空间、目标、会话、用户及输入摘要的审计模板
     * @param downstream 原始下游事件帧消费者
     * @return 带审计能力的事件帧消费者
     */
    public Consumer<String> wrap(RunRecordEntity template, Consumer<String> downstream) {
        long startedAt = System.currentTimeMillis();
        return data -> {
            downstream.accept(data);
            recordIfTerminal(template, data, startedAt);
        };
    }

    private void recordIfTerminal(RunRecordEntity template, String data, long startedAt) {
        try {
            JsonNode root = objectMapper.readTree(data);
            String eventType = root.path("event_type").asText("");
            boolean terminal = EVENT_FINISHED.equals(eventType)
                    || EVENT_ERROR.equals(eventType)
                    || EVENT_APPROVAL.equals(eventType);
            if (!terminal) {
                return;
            }
            JsonNode payload = root.path("payload");
            RunRecordEntity record = copyTemplate(template);
            record.setRunId(root.path("run_id").asText("unknown"));
            record.setEngineNodeId(StringUtils.defaultIfBlank(
                    payload.path("engine_node_id").asText(""), root.path("node_id").asText("")));
            record.setStatus(EVENT_ERROR.equals(eventType) ? "ERROR" : "SUCCESS");
            long elapsed = System.currentTimeMillis() - startedAt;
            record.setDurationMs(payload.path("duration_ms").asLong(elapsed));
            record.setToolCallCount(payload.path("tool_call_count").asInt(0));
            record.setEstimatedTokens(payload.path("estimated_tokens").asInt(0));
            if (EVENT_ERROR.equals(eventType)) {
                record.setErrorMessage(root.path("delta").asText(""));
            }
            record.normalize();
            runRecordGateway.saveRunRecord(record);
        } catch (Exception e) {
            logger.warn("解析或落库运行审计记录失败，不影响主流程推送", e);
        }
    }

    private RunRecordEntity copyTemplate(RunRecordEntity template) {
        RunRecordEntity record = new RunRecordEntity();
        record.setSpaceId(template.getSpaceId());
        record.setTargetType(template.getTargetType());
        record.setTargetCode(template.getTargetCode());
        record.setSessionId(template.getSessionId());
        record.setUserId(template.getUserId());
        record.setQueryPreview(template.getQueryPreview());
        return record;
    }
}
