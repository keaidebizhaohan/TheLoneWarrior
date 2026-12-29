package com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import lombok.Data;

import java.util.UUID;

/**
 * 智能体应用领域实体（充血模型，纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class AgentAppEntity {

    private static final String TYPE_WORKFLOW = "WORKFLOW_AGENT";
    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_PUBLISHED = "PUBLISHED";
    private static final String STATUS_OFFLINE = "OFFLINE";

    private Long id;
    private String spaceId;
    private String agentCode;
    private String name;
    private String description;
    private String icon;
    private String agentType;
    private String status;
    private String modelCode;
    private String systemPrompt;
    private String welcomeMessage;
    private String suggestedQuestionsJson;
    private String toolCodesJson;
    private String skillCodesJson;
    private String kbCodesJson;
    private String workflowCode;
    private String subAgentCodesJson;
    private Boolean sandboxEnabled;
    private Boolean sandboxApprovalRequired;
    private Boolean longTermMemoryEnabled;
    private String variablesJson;
    private String apiKey;

    /**
     * 校验智能体类型约束与默认 JSON 字段规范化。
     */
    public void validateAndNormalize() {
        if (TYPE_WORKFLOW.equals(this.agentType) && (this.workflowCode == null || this.workflowCode.trim().isEmpty())) {
            throw new AdpDomainException("VALIDATION_ERROR", "工作流型智能体必须绑定一个有效的工作流编码");
        }
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.status == null || this.status.trim().isEmpty()) {
            this.status = STATUS_DRAFT;
        }
        if (this.systemPrompt == null || this.systemPrompt.trim().isEmpty()) {
            this.systemPrompt = "你是一个专业的企业级 AI 智能助手。";
        }
        this.suggestedQuestionsJson = defaultJsonArray(this.suggestedQuestionsJson);
        this.toolCodesJson = defaultJsonArray(this.toolCodesJson);
        this.skillCodesJson = defaultJsonArray(this.skillCodesJson);
        this.kbCodesJson = defaultJsonArray(this.kbCodesJson);
        this.subAgentCodesJson = defaultJsonArray(this.subAgentCodesJson);
        if (this.variablesJson == null || this.variablesJson.trim().isEmpty()) {
            this.variablesJson = "{}";
        }
        if (this.sandboxEnabled == null) {
            this.sandboxEnabled = Boolean.TRUE;
        }
        if (this.sandboxApprovalRequired == null) {
            this.sandboxApprovalRequired = Boolean.FALSE;
        }
        if (this.longTermMemoryEnabled == null) {
            this.longTermMemoryEnabled = Boolean.TRUE;
        }
        if (STATUS_PUBLISHED.equals(this.status) && (this.apiKey == null || this.apiKey.trim().isEmpty())) {
            rotateApiKey();
        }
    }

    /**
     * 领域行为：发布上线智能体（若尚未分配对外 OpenAPI 密钥则自动签发）。
     */
    public void publish() {
        if (this.modelCode == null || this.modelCode.trim().isEmpty()) {
            throw new AdpDomainException("STATUS_ERROR", "未配置主大模型的智能体不允许发布上线");
        }
        this.status = STATUS_PUBLISHED;
        if (this.apiKey == null || this.apiKey.trim().isEmpty()) {
            rotateApiKey();
        }
    }

    /**
     * 领域行为：签发或轮换智能体对外 OpenAPI 密钥。
     */
    public void rotateApiKey() {
        String raw = UUID.randomUUID().toString().replace("-", "");
        this.apiKey = "lw-sk-" + raw;
    }

    /**
     * 领域行为：下线智能体。
     */
    public void offline() {
        this.status = STATUS_OFFLINE;
    }

    private String defaultJsonArray(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "[]";
        }
        return raw;
    }
}
