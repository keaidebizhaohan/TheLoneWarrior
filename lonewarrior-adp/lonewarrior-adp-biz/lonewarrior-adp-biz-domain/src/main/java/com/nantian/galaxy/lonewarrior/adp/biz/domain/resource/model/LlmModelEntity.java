package com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import lombok.Data;

/**
 * 大模型配置领域实体（充血模型，纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class LlmModelEntity {

    private static final Integer DEFAULT_CONTEXT_LENGTH = 32768;
    private static final Integer DEFAULT_MAX_TOKENS = 4096;

    private Long id;
    private String spaceId;
    private String modelCode;
    private String name;
    private String provider;
    private String modelName;
    private String modelType;
    private String baseUrl;
    private String apiKey;
    private Integer contextLength;
    private Integer maxTokens;
    private Boolean enabled;

    /**
     * 校验模型连接协议并填充合理领域缺省值。
     */
    public void validateAndNormalize() {
        if (this.baseUrl == null || (!this.baseUrl.startsWith("http://")
                && !this.baseUrl.startsWith("https://")
                && !this.baseUrl.startsWith("mock://"))) {
            throw new AdpDomainException("VALIDATION_ERROR", "模型地址必须以 http://、https:// 或 mock:// 开头");
        }
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.modelType == null || this.modelType.trim().isEmpty()) {
            this.modelType = "CHAT";
        }
        if (this.contextLength == null || this.contextLength <= 0) {
            this.contextLength = DEFAULT_CONTEXT_LENGTH;
        }
        if (this.maxTokens == null || this.maxTokens <= 0) {
            this.maxTokens = DEFAULT_MAX_TOKENS;
        }
        if (this.enabled == null) {
            this.enabled = Boolean.TRUE;
        }
    }
}
