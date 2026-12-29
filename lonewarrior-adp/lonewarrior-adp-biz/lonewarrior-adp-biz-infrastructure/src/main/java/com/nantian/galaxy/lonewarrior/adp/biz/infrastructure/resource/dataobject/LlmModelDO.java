package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.util.Date;

/**
 * 大模型配置表数据对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Entity
@Table(name = "adp_llm_model")
@EntityListeners(AuditingEntityListener.class)
public class LlmModelDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "space_id", nullable = false, length = 64)
    private String spaceId = "default";

    @Column(name = "model_code", nullable = false, unique = true, length = 64)
    private String modelCode;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "provider", nullable = false, length = 64)
    private String provider;

    @Column(name = "model_name", nullable = false, length = 128)
    private String modelName;

    @Column(name = "model_type", nullable = false, length = 32)
    private String modelType = "CHAT";

    @Column(name = "base_url", nullable = false, length = 500)
    private String baseUrl;

    @Column(name = "api_key", length = 500)
    private String apiKey = "";

    @Column(name = "context_length", nullable = false)
    private Integer contextLength = 32768;

    @Column(name = "max_tokens", nullable = false)
    private Integer maxTokens = 4096;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled = Boolean.TRUE;

    @Column(name = "deleted", nullable = false)
    private Integer deleted = 0;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Date createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Date updatedAt;
}
