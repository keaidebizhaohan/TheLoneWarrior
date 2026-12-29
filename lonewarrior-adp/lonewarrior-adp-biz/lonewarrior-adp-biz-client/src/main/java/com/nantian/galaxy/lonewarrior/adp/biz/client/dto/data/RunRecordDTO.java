package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 单次运行遥测与审计记录展示 DTO。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Data
@Schema(description = "单次运行遥测审计记录DTO")
public class RunRecordDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "运行唯一ID", example = "run_a1b2c3d4")
    private String runId;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "目标类型: AGENT / WORKFLOW / OPEN_API", example = "AGENT")
    private String targetType;

    @Schema(description = "目标编码", example = "ops-copilot")
    private String targetCode;

    @Schema(description = "会话编码", example = "sess_9f8a7b6c")
    private String sessionId;

    @Schema(description = "触发用户ID", example = "admin")
    private String userId;

    @Schema(description = "执行该任务的Python无状态节点ID", example = "local-engine-1")
    private String engineNodeId;

    @Schema(description = "状态: SUCCESS / ERROR", example = "SUCCESS")
    private String status;

    @Schema(description = "端到端耗时(毫秒)", example = "680")
    private Long durationMs;

    @Schema(description = "工具调用总次数", example = "1")
    private Integer toolCallCount;

    @Schema(description = "估算Token数", example = "420")
    private Integer estimatedTokens;

    @Schema(description = "输入摘要", example = "请用沙箱统计报表")
    private String queryPreview;

    @Schema(description = "错误信息", example = "")
    private String errorMessage;

    @Schema(description = "创建时间")
    private Date createdAt;
}
