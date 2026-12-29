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
 * 工具与 MCP 插件表数据对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Entity
@Table(name = "adp_tool_plugin")
@EntityListeners(AuditingEntityListener.class)
public class ToolPluginDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "space_id", nullable = false, length = 64)
    private String spaceId = "default";

    @Column(name = "tool_code", nullable = false, unique = true, length = 64)
    private String toolCode;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "display_name", nullable = false, length = 128)
    private String displayName;

    @Column(name = "tool_type", nullable = false, length = 32)
    private String toolType = "API";

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "endpoint_url", nullable = false, length = 500)
    private String endpointUrl;

    @Column(name = "request_method", nullable = false, length = 16)
    private String requestMethod = "POST";

    @Lob
    @Column(name = "input_schema_json")
    private String inputSchemaJson = "{}";

    @Lob
    @Column(name = "param_mappings_json")
    private String paramMappingsJson = "[]";

    @Lob
    @Column(name = "auth_config_json")
    private String authConfigJson = "{}";

    @Column(name = "require_approval", nullable = false)
    private Boolean requireApproval = Boolean.FALSE;

    @Column(name = "published", nullable = false)
    private Boolean published = Boolean.TRUE;

    @Column(name = "deleted", nullable = false)
    private Integer deleted = 0;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Date createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Date updatedAt;
}
