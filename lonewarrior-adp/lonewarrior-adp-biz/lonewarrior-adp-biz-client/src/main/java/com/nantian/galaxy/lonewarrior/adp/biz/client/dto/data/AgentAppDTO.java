package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentStatusEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 智能体应用全量配置数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "智能体应用全量配置DTO")
public class AgentAppDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "智能体唯一编码", example = "ops-copilot")
    private String agentCode;

    @Schema(description = "智能体名称", example = "运维研发全能助手")
    private String name;

    @Schema(description = "应用描述", example = "具备沙箱分析、长期记忆与工作流编排能力的智能体")
    private String description;

    @Schema(description = "图标", example = "robot")
    private String icon;

    @Schema(description = "智能体类型", example = "REACT_AGENT")
    private AgentTypeEnum agentType;

    @Schema(description = "生命周期状态", example = "PUBLISHED")
    private AgentStatusEnum status;

    @Schema(description = "主模型编码", example = "mock-local")
    private String modelCode;

    @Schema(description = "系统提示词", example = "你是一个专业的企业级AI开发与数据分析专家。")
    private String systemPrompt;

    @Schema(description = "欢迎语", example = "你好！我可以帮你分析上传的数据、调用API插件或运行工作流。")
    private String welcomeMessage;

    @Schema(description = "推荐问题JSON数组", example = "[\"帮我用沙箱统计一份CSV报表\"]")
    private String suggestedQuestionsJson;

    @Schema(description = "绑定工具编码JSON数组", example = "[\"order_query_api\"]")
    private String toolCodesJson;

    @Schema(description = "绑定技能编码JSON数组", example = "[\"sql-audit-skill\"]")
    private String skillCodesJson;

    @Schema(description = "绑定知识库编码JSON数组", example = "[\"ops-runbook\"]")
    private String kbCodesJson;

    @Schema(description = "绑定工作流编码", example = "credit_eval_flow")
    private String workflowCode;

    @Schema(description = "绑定子智能体编码JSON数组", example = "[]")
    private String subAgentCodesJson;

    @Schema(description = "是否启用沙箱", example = "true")
    private Boolean sandboxEnabled;

    @Schema(description = "沙箱操作是否需要人工审批", example = "false")
    private Boolean sandboxApprovalRequired;

    @Schema(description = "是否启用外部长期记忆", example = "true")
    private Boolean longTermMemoryEnabled;

    @Schema(description = "会话变量JSON", example = "{}")
    private String variablesJson;

    @Schema(description = "对外开放OpenAPI鉴权密钥", example = "lw-sk-9a8b7c6d")
    private String apiKey;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
