package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 技能包保存写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "保存技能包命令")
public class SkillPackageSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @NotBlank(message = "技能编码不能为空")
    @Schema(description = "技能唯一编码", example = "sql-audit-skill")
    private String skillCode;

    @NotBlank(message = "技能名称不能为空")
    @Schema(description = "技能名称", example = "SQL安全审计规范")
    private String name;

    @Schema(description = "技能说明", example = "注入SQL索引与慢查询优化规范")
    private String description;

    @NotBlank(message = "SKILL.md内容不能为空")
    @Schema(description = "SKILL.md核心规范正文", example = "# SQL Audit")
    private String skillMarkdown;

    @Schema(description = "文件目录树JSON", example = "[\"SKILL.md\",\"skill.json\"]")
    private String fileTreeJson;

    @Schema(description = "是否发布", example = "true")
    private Boolean published;
}
