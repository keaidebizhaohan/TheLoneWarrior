package com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model;

import lombok.Data;

/**
 * 知识库文档领域实体（纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class KnowledgeDocEntity {

    private Long id;
    private String spaceId;
    private String kbCode;
    private String title;
    private String content;
    private String tags;

    /**
     * 规范化缺省空间字段。
     */
    public void normalize() {
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.tags == null) {
            this.tags = "";
        }
    }
}
