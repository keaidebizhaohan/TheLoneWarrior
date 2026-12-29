package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.dataobject;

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
 * 运行遥测与审计记录表数据对象。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Data
@Entity
@Table(name = "adp_run_record")
@EntityListeners(AuditingEntityListener.class)
public class RunRecordDO {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 运行唯一ID */
    @Column(name = "run_id", nullable = false, length = 64)
    private String runId;

    /** 所属空间编码 */
    @Column(name = "space_id", nullable = false, length = 64)
    private String spaceId = "default";

    /** 运行目标类型 */
    @Column(name = "target_type", nullable = false, length = 32)
    private String targetType;

    /** 智能体或工作流编码 */
    @Column(name = "target_code", nullable = false, length = 64)
    private String targetCode;

    /** 关联会话ID */
    @Column(name = "session_id", nullable = false, length = 64)
    private String sessionId;

    /** 触发用户ID */
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId = "admin";

    /** 执行节点ID */
    @Column(name = "engine_node_id", length = 64)
    private String engineNodeId = "";

    /** 运行状态 */
    @Column(name = "status", nullable = false, length = 32)
    private String status = "SUCCESS";

    /** 耗时毫秒 */
    @Column(name = "duration_ms", nullable = false)
    private Long durationMs = 0L;

    /** 工具调用次数 */
    @Column(name = "tool_call_count", nullable = false)
    private Integer toolCallCount = 0;

    /** 估算Token数 */
    @Column(name = "estimated_tokens", nullable = false)
    private Integer estimatedTokens = 0;

    /** 输入摘要 */
    @Column(name = "query_preview", length = 500)
    private String queryPreview = "";

    /** 异常信息 */
    @Column(name = "error_message", length = 1000)
    private String errorMessage = "";

    /** 逻辑删除标记 */
    @Column(name = "deleted", nullable = false)
    private Integer deleted = 0;

    /** 创建时间 */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Date createdAt;

    /** 更新时间 */
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Date updatedAt;
}
