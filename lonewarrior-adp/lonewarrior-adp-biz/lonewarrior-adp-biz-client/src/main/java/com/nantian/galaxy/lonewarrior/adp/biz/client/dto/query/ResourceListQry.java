package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 按空间与关键字过滤平台资源的通用读查询对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "平台资源通用列表查询参数")
public class ResourceListQry implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "名称或编码模糊检索词", example = "qwen")
    private String keyword;

    @Schema(description = "分类或子分组过滤编码", example = "ops-runbook")
    private String groupCode;

    @Schema(description = "用户ID", example = "admin")
    private String userId;

    @Schema(description = "会话ID", example = "sess_001")
    private String sessionId;

    @Schema(description = "页码(从0开始)", example = "0")
    private Integer pageNumber;

    @Schema(description = "每页条数", example = "20")
    private Integer pageSize;
}
