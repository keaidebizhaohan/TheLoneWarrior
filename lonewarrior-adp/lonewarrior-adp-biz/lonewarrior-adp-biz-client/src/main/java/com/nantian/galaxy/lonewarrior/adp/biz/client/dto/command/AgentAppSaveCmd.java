package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentStatusEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 智能体应用创建或全量更新写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "保存智能体应用全量配置命令")
public class AgentAppSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @NotBlank(message = "智能体编码不能为空")
    @Schema(description = "智能体唯一编码", example = "ops-copilot")
    private String agentCode;

    @NotBlank(message = "智能体名称不能为空")
    @Schema(description = "智能体名称", example = "运维研发全能助手")
    private String name;

    @Schema(description = "应用描述", example = "支持沙箱分析、长期记忆与工具调用")
    private String description;

    @Schema(description = "图标标识", example = "robot")
    private String icon;

    @NotNull(message = "智能体类型不能为空")
    @Schema(description = "类型: REACT_AGENT / WORKFLOW_AGENT / MULTI_AGENT", example = "REACT_AGENT")
    private AgentTypeEnum agentType;

    @Schema(description = "状态: DRAFT / PUBLISHED / OFFLINE", example = "PUBLISHED")
    private AgentStatusEnum status;

    @NotBlank(message = "主模型编码不能为空")
    @Schema(description = "主模型编码", example = "mock-local")
    private String modelCode;

    @Schema(description = "系统提示词", example = "你是一个专业的企业级AI助手。")
    private String systemPrompt;

    @Schema(description = "欢迎语", example = "你好！请问有什么可以帮你？")
    private String welcomeMessage;

    @Schema(description = "推荐问题JSON数组", example = "[]")
    private String suggestedQuestionsJson;

    @Schema(description = "绑定工具编码JSON数组", example = "[]")
    private String toolCodesJson;

    @Schema(description = "绑定技能编码JSON数组", example = "[]")
    private String skillCodesJson;

    @Schema(description = "绑定知识库编码JSON数组", example = "[]")
    private String kbCodesJson;

    @Schema(description = "绑定工作流编码", example = "")
    private String workflowCode;

    @Schema(description = "绑定子智能体编码JSON数组", example = "[]")
    private String subAgentCodesJson;

    @Schema(description = "是否启用沙箱", example = "true")
    private Boolean sandboxEnabled;

    @Schema(description = "沙箱操作是否需要人工审批", example = "false")
    private Boolean sandboxApprovalRequired;

    @Schema(description = "是否启用长期记忆", example = "true")
    private Boolean longTermMemoryEnabled;

    @Schema(description = "会话变量JSON", example = "{}")
    private String variablesJson;
}
