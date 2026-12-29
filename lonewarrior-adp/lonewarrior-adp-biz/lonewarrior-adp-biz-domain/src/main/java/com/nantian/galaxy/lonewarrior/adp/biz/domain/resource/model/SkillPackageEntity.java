package com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import lombok.Data;

/**
 * 技能包领域实体（充血模型，纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class SkillPackageEntity {

    private Long id;
    private String spaceId;
    private String skillCode;
    private String name;
    private String description;
    private String skillMarkdown;
    private String fileTreeJson;
    private Boolean published;

    /**
     * 校验技能包编码安全性（防目录穿越）与规范正文。
     */
    public void validateAndNormalize() {
        if (this.skillCode == null || this.skillCode.contains("..") || this.skillCode.contains("/")) {
            throw new AdpDomainException("VALIDATION_ERROR", "技能编码包含非法路径字符");
        }
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.fileTreeJson == null || this.fileTreeJson.trim().isEmpty()) {
            this.fileTreeJson = "[\"SKILL.md\",\"skill.json\"]";
        }
        if (this.published == null) {
            this.published = Boolean.TRUE;
        }
    }
}
