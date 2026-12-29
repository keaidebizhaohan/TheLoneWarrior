package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.util.Date;

/**
 * 知识库文档表数据对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Entity
@Table(name = "adp_knowledge_doc")
@EntityListeners(AuditingEntityListener.class)
public class KnowledgeDocDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "space_id", nullable = false, length = 64)
    private String spaceId = "default";

    @Column(name = "kb_code", nullable = false, length = 64)
    private String kbCode;

    @Column(name = "title", nullable = false, length = 256)
    private String title;

    @Lob
    @Column(name = "content", nullable = false)
    private String content;

    @Column(name = "tags", length = 256)
    private String tags = "";

    @Column(name = "deleted", nullable = false)
    private Integer deleted = 0;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Date createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Date updatedAt;
}
