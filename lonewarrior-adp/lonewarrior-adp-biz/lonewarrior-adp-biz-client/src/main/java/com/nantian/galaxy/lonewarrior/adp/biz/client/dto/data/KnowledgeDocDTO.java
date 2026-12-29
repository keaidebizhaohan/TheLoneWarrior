package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 知识库文档数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "知识库文档DTO")
public class KnowledgeDocDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "知识库分组编码", example = "ops-runbook")
    private String kbCode;

    @Schema(description = "文档标题", example = "核心网关应急处置手册")
    private String title;

    @Schema(description = "文档内容", example = "当上游延迟超过3s时优先检查连接池...")
    private String content;

    @Schema(description = "标签", example = "gateway,sre")
    private String tags;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
