package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 工作空间数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "工作空间展示DTO")
public class SpaceDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "空间唯一编码", example = "default")
    private String spaceCode;

    @Schema(description = "空间名称", example = "默认研发空间")
    private String name;

    @Schema(description = "空间类型: PERSONAL / TEAM", example = "TEAM")
    private String spaceType;

    @Schema(description = "空间描述", example = "企业级AI应用协同空间")
    private String description;

    @Schema(description = "负责人用户ID", example = "admin")
    private String ownerUserId;

    @Schema(description = "创建时间")
    private Date createdAt;
}
