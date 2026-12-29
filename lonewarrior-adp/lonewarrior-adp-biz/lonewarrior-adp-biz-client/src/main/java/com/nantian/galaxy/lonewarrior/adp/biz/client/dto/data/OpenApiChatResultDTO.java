package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 智能体对外 OpenAPI 同步对话聚合响应 DTO。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Data
@Schema(description = "智能体对外OpenAPI同步对话结果DTO")
public class OpenApiChatResultDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "本次运行ID", example = "run_9a8b7c6d")
    private String runId;

    @Schema(description = "会话编码", example = "ext_sess_001")
    private String sessionId;

    @Schema(description = "智能体编码", example = "ops-copilot")
    private String agentCode;

    @Schema(description = "最终模型回复正文", example = "平台采用管理面与无状态执行面解耦架构...")
    private String answer;

    @Schema(description = "模型深度思考过程", example = "正在检索知识库...")
    private String thinking;

    @Schema(description = "本次触发的工具调用明细")
    private List<Map<String, Object>> toolCalls;

    @Schema(description = "本次生成的沙箱文件产物")
    private List<Map<String, Object>> artifacts;

    @Schema(description = "命中的Python无状态引擎节点ID", example = "local-engine-1")
    private String engineNodeId;

    @Schema(description = "端到端耗时(毫秒)", example = "845")
    private Long durationMs;

    @Schema(description = "工具调用次数", example = "1")
    private Integer toolCallCount;
}
