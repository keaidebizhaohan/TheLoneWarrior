package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 面向第三方业务系统开放的智能体 OpenAPI 对话命令。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Data
@Schema(description = "智能体对外OpenAPI调用请求命令")
public class OpenApiChatCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "智能体唯一编码(由URL路径注入)", example = "ops-copilot")
    private String agentCode;

    @Schema(description = "OpenAPI鉴权密钥(由请求头注入)", example = "lw-sk-9a8b7c6d")
    private String apiKey;

    @Schema(description = "会话ID(为空时自动生成独立单轮会话)", example = "ext_sess_001")
    private String sessionId;

    @Schema(description = "外部调用方用户ID", example = "partner_user_01")
    private String userId;

    @NotBlank(message = "对话提问 query 不能为空")
    @Schema(description = "用户输入问题", example = "请简述平台的无状态架构优势")
    private String query;

    @Schema(description = "是否以SSE流式输出(默认false返回同步JSON)", example = "false")
    private Boolean stream;

    @Schema(description = "可选扩展输入变量")
    private Map<String, Object> inputs;
}
