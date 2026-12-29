package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 对话会话数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "对话会话DTO")
public class ChatSessionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "全局会话编码(用于Nginx Sticky路由)", example = "sess_9f8a7b6c")
    private String sessionCode;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "关联智能体编码", example = "ops-copilot")
    private String agentCode;

    @Schema(description = "用户ID", example = "admin")
    private String userId;

    @Schema(description = "会话标题", example = "生产集群日志沙箱分析")
    private String title;

    @Schema(description = "是否置顶", example = "false")
    private Boolean pinned;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
