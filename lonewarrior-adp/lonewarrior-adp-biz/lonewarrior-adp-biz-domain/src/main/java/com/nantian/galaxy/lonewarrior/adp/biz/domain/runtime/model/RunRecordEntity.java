package com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.model;

import lombok.Data;

/**
 * 运行遥测与审计记录领域实体（纯 JDK 对象，零框架依赖）。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Data
public class RunRecordEntity {

    private Long id;
    private String runId;
    private String spaceId;
    private String targetType;
    private String targetCode;
    private String sessionId;
    private String userId;
    private String engineNodeId;
    private String status;
    private Long durationMs;
    private Integer toolCallCount;
    private Integer estimatedTokens;
    private String queryPreview;
    private String errorMessage;

    /**
     * 规范化默认值与截断摘要长度，确保入库字段不越界。
     */
    public void normalize() {
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.status == null || this.status.trim().isEmpty()) {
            this.status = "SUCCESS";
        }
        if (this.durationMs == null || this.durationMs < 0L) {
            this.durationMs = 0L;
        }
        if (this.toolCallCount == null || this.toolCallCount < 0) {
            this.toolCallCount = 0;
        }
        if (this.estimatedTokens == null || this.estimatedTokens < 0) {
            this.estimatedTokens = 0;
        }
        if (this.queryPreview != null && this.queryPreview.length() > 480) {
            this.queryPreview = this.queryPreview.substring(0, 480);
        }
        if (this.errorMessage != null && this.errorMessage.length() > 950) {
            this.errorMessage = this.errorMessage.substring(0, 950);
        }
    }
}
