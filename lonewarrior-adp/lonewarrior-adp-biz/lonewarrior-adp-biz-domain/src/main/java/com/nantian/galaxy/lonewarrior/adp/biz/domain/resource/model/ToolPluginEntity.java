package com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import lombok.Data;

/**
 * 工具与 MCP 插件领域实体（充血模型，纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class ToolPluginEntity {

    private Long id;
    private String spaceId;
    private String toolCode;
    private String name;
    private String displayName;
    private String toolType;
    private String description;
    private String endpointUrl;
    private String requestMethod;
    private String inputSchemaJson;
    private String paramMappingsJson;
    private String authConfigJson;
    private Boolean requireApproval;
    private Boolean published;

    /**
     * 校验工具定义完整性并补齐 JSON 默认结构。
     */
    public void validateAndNormalize() {
        if (this.endpointUrl == null || (!this.endpointUrl.startsWith("http://") && !this.endpointUrl.startsWith("https://"))) {
            throw new AdpDomainException("VALIDATION_ERROR", "工具或MCP端点地址必须以 http:// 或 https:// 开头");
        }
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.requestMethod == null || this.requestMethod.trim().isEmpty()) {
            this.requestMethod = "POST";
        } else {
            this.requestMethod = this.requestMethod.trim().toUpperCase();
        }
        if (this.inputSchemaJson == null || this.inputSchemaJson.trim().isEmpty()) {
            this.inputSchemaJson = "{\"type\":\"object\",\"properties\":{}}";
        }
        if (this.paramMappingsJson == null || this.paramMappingsJson.trim().isEmpty()) {
            this.paramMappingsJson = "[]";
        }
        if (this.authConfigJson == null || this.authConfigJson.trim().isEmpty()) {
            this.authConfigJson = "{\"enabled\":false,\"auth_type\":\"NONE\"}";
        }
        if (this.requireApproval == null) {
            this.requireApproval = Boolean.FALSE;
        }
        if (this.published == null) {
            this.published = Boolean.TRUE;
        }
    }
}
