package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 修改对话会话标题或置顶状态的写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Data
@Schema(description = "修改对话会话命令")
public class ChatSessionModifyCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "会话编码不能为空")
    @Schema(description = "全局会话编码", example = "sess_9f8a7b6c")
    private String sessionCode;

    @Schema(description = "新会话标题", example = "核心风控报表分析")
    private String title;

    @Schema(description = "是否置顶", example = "true")
    private Boolean pinned;
}
