package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 运行态触发 Agent 流式对话、工作流运行、人工审批与停止的请求命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "运行时执行与控制命令")
public class RuntimeExecuteCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "智能体唯一编码(Agent对话或沙箱操作必填)", example = "ops-copilot")
    private String agentCode;

    @Schema(description = "工作流唯一编码(独立运行工作流必填)", example = "credit_eval_flow")
    private String workflowCode;

    @NotBlank(message = "会话编码不能为空")
    @Schema(description = "会话唯一编码(用于Nginx一致性哈希粘性路由)", example = "sess_001")
    private String sessionId;

    @Schema(description = "运行实例ID(停止或审批时必填)", example = "run_abc123")
    private String runId;

    @Schema(description = "当前用户ID", example = "admin")
    private String userId;

    @Schema(description = "用户提问文本", example = "请帮我分析刚上传的销售CSV数据")
    private String query;

    @Schema(description = "本次关联的沙箱已上传文件名列表")
    private List<String> uploadedFiles;

    @Schema(description = "工作流输入参数或动态会话变量")
    private Map<String, Object> inputs;

    @Schema(description = "人工审批结果(true-批准 false-拒绝)", example = "true")
    private Boolean approved;

    @Schema(description = "人工审批备注", example = "确认安全，允许执行")
    private String comment;

    @Schema(description = "沙箱下载文件路径或长期记忆写入文本", example = "/workspace/report.csv")
    private String targetContent;

    @Schema(description = "待在线调试的工具编码", example = "order_query_api")
    private String toolCode;
}
