package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject;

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
 * 对话会话表数据对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Entity
@Table(name = "adp_chat_session")
@EntityListeners(AuditingEntityListener.class)
public class ChatSessionDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_code", nullable = false, unique = true, length = 64)
    private String sessionCode;

    @Column(name = "space_id", nullable = false, length = 64)
    private String spaceId = "default";

    @Column(name = "agent_code", nullable = false, length = 64)
    private String agentCode;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId = "admin";

    @Column(name = "title", nullable = false, length = 256)
    private String title = "新对话";

    @Column(name = "pinned", nullable = false)
    private Boolean pinned = Boolean.FALSE;

    @Column(name = "deleted", nullable = false)
    private Integer deleted = 0;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Date createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Date updatedAt;
}
