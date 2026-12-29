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
 * 工作空间表数据对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Entity
@Table(name = "adp_space")
@EntityListeners(AuditingEntityListener.class)
public class SpaceDO {

    /**
     * 主键ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 空间唯一编码
     */
    @Column(name = "space_code", nullable = false, unique = true, length = 64)
    private String spaceCode;

    /**
     * 空间名称
     */
    @Column(name = "name", nullable = false, length = 128)
    private String name;

    /**
     * 空间类型: PERSONAL / TEAM
     */
    @Column(name = "space_type", nullable = false, length = 32)
    private String spaceType;

    /**
     * 空间描述
     */
    @Column(name = "description", length = 500)
    private String description = "";

    /**
     * 负责人用户ID
     */
    @Column(name = "owner_user_id", nullable = false, length = 64)
    private String ownerUserId = "admin";

    /**
     * 逻辑删除标记
     */
    @Column(name = "deleted", nullable = false)
    private Integer deleted = 0;

    /**
     * 创建时间
     */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Date createdAt;

    /**
     * 更新时间
     */
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Date updatedAt;
}
