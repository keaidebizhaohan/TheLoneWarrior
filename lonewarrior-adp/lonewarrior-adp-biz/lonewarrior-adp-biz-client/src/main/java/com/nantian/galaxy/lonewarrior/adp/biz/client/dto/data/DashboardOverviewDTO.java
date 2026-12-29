package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 工作台总览大盘聚合指标与运行轨迹 DTO。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Data
@Schema(description = "工作台总览大盘聚合DTO")
public class DashboardOverviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "智能体总数", example = "4")
    private Long agentTotal;

    @Schema(description = "已发布上线智能体数", example = "3")
    private Long agentPublished;

    @Schema(description = "可视化DAG工作流总数", example = "2")
    private Long workflowTotal;

    @Schema(description = "大模型配置总数", example = "4")
    private Long modelTotal;

    @Schema(description = "API/MCP工具总数", example = "3")
    private Long toolTotal;

    @Schema(description = "技能包总数", example = "2")
    private Long skillTotal;

    @Schema(description = "知识库文档总篇数", example = "5")
    private Long knowledgeDocTotal;

    @Schema(description = "已构建LightRAG图谱工作区数", example = "1")
    private Long lightRagWorkspaceTotal;

    @Schema(description = "累计运行总次数", example = "28")
    private Long runTotal;

    @Schema(description = "成功运行次数", example = "27")
    private Long runSuccessCount;

    @Schema(description = "运行成功率百分比(0~100)", example = "96.4")
    private Double successRate;

    @Schema(description = "平均运行耗时(毫秒)", example = "740")
    private Long avgDurationMs;

    @Schema(description = "当前活跃Python引擎节点ID", example = "local-engine-1")
    private String activeEngineNodeId;

    @Schema(description = "当前引擎健康状态", example = "UP")
    private String engineStatus;

    @Schema(description = "无状态引擎集群各节点累计命中次数分布")
    private Map<String, Long> engineNodeHits;

    @Schema(description = "最近15条运行遥测审计轨迹")
    private List<RunRecordDTO> recentRuns;
}
