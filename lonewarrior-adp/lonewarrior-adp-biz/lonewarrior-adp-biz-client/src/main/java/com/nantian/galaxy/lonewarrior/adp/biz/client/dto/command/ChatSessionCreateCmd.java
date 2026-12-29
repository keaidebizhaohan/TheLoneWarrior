package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 新建对话会话写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "新建对话会话命令")
public class ChatSessionCreateCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @NotBlank(message = "智能体编码不能为空")
    @Schema(description = "关联智能体编码", example = "ops-copilot")
    private String agentCode;

    @Schema(description = "用户ID", example = "admin")
    private String userId;

    @Schema(description = "会话标题", example = "新对话")
    private String title;
}
