package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 知识库文档保存写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "保存知识库文档命令")
public class KnowledgeDocSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @NotBlank(message = "知识库分组编码不能为空")
    @Schema(description = "知识库分组编码", example = "ops-runbook")
    private String kbCode;

    @NotBlank(message = "文档标题不能为空")
    @Schema(description = "文档标题", example = "核心网关应急预案")
    private String title;

    @NotBlank(message = "文档内容不能为空")
    @Schema(description = "文档内容", example = "Nginx Sticky哈希策略说明...")
    private String content;

    @Schema(description = "标签", example = "nginx,ha")
    private String tags;
}
