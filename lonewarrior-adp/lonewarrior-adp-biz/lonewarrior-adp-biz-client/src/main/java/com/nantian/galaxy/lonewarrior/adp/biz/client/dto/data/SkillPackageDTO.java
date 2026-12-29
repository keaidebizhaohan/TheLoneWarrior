package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 技能包数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "技能包DTO")
public class SkillPackageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "技能唯一编码", example = "sql-audit-skill")
    private String skillCode;

    @Schema(description = "技能名称", example = "SQL安全审计规范")
    private String name;

    @Schema(description = "技能描述", example = "为Agent注入金融级SQL编写与索引审计能力")
    private String description;

    @Schema(description = "SKILL.md规范全文", example = "# SQL Audit Skill")
    private String skillMarkdown;

    @Schema(description = "文件目录树JSON", example = "[\"SKILL.md\",\"skill.json\"]")
    private String fileTreeJson;

    @Schema(description = "是否已发布", example = "true")
    private Boolean published;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
