package com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model;

import lombok.Data;

import java.util.UUID;

/**
 * 对话会话领域实体（纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class ChatSessionEntity {

    private Long id;
    private String sessionCode;
    private String spaceId;
    private String agentCode;
    private String userId;
    private String title;
    private Boolean pinned;

    /**
     * 初始化新会话的全局唯一编码（该编码将作为 Nginx 一致性哈希粘性路由键）。
     */
    public void initializeNewSession() {
        if (this.sessionCode == null || this.sessionCode.trim().isEmpty()) {
            String rawUuid = UUID.randomUUID().toString().replace("-", "");
            this.sessionCode = "sess_" + rawUuid.substring(0, 16);
        }
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.userId == null || this.userId.trim().isEmpty()) {
            this.userId = "admin";
        }
        if (this.title == null || this.title.trim().isEmpty()) {
            this.title = "新对话";
        }
        if (this.pinned == null) {
            this.pinned = Boolean.FALSE;
        }
    }

    /**
     * 领域行为：更新会话标题或置顶状态。
     *
     * @param newTitle 新标题（为 null 或空串时不修改）
     * @param newPinned 新置顶标记（为 null 时不修改）
     */
    public void applyModification(String newTitle, Boolean newPinned) {
        if (newTitle != null && !newTitle.trim().isEmpty()) {
            String trimmed = newTitle.trim();
            this.title = trimmed.length() > 200 ? trimmed.substring(0, 200) : trimmed;
        }
        if (newPinned != null) {
            this.pinned = newPinned;
        }
    }
}
