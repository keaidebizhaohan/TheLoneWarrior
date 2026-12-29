package com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import lombok.Data;

/**
 * 工作空间领域实体（充血模型，纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class SpaceEntity {

    private static final String TYPE_PERSONAL = "PERSONAL";
    private static final String TYPE_TEAM = "TEAM";

    private Long id;
    private String spaceCode;
    private String name;
    private String spaceType;
    private String description;
    private String ownerUserId;

    /**
     * 校验并规范化空间领域规则。
     */
    public void validateAndNormalize() {
        if (this.spaceCode == null || this.spaceCode.trim().isEmpty()) {
            throw new AdpDomainException("PARAM_ERROR", "空间编码不能为空");
        }
        this.spaceCode = this.spaceCode.trim();
        if (this.spaceType == null || this.spaceType.trim().isEmpty()) {
            this.spaceType = TYPE_TEAM;
        } else {
            this.spaceType = this.spaceType.trim().toUpperCase();
        }
        if (!TYPE_PERSONAL.equals(this.spaceType) && !TYPE_TEAM.equals(this.spaceType)) {
            throw new AdpDomainException("VALIDATION_ERROR", "空间类型仅支持 PERSONAL 或 TEAM");
        }
        if (this.ownerUserId == null || this.ownerUserId.trim().isEmpty()) {
            this.ownerUserId = "admin";
        }
    }
}
