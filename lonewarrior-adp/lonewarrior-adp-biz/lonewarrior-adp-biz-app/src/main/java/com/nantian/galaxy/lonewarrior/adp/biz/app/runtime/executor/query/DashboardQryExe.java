package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.query;

import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query.AgentAppQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query.PlatformResourceQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query.WorkflowQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentStatusEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.DashboardOverviewDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RunRecordDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.AgentEngineRuntimeGateway;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作台总览大盘聚合查询执行器（严格遵循 CQRS 读链路，仅依赖 QueryTunnel 与防腐 Gateway，不接触任何 DO）。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
@Component
public class DashboardQryExe {

    private static final int MAX_RECENT_RUNS = 15;

    private final AgentAppQueryTunnel agentQueryTunnel;
    private final WorkflowQueryTunnel workflowQueryTunnel;
    private final PlatformResourceQueryTunnel resourceQueryTunnel;
    private final DashboardQueryTunnel dashboardQueryTunnel;
    private final AgentEngineRuntimeGateway runtimeGateway;

    public DashboardQryExe(AgentAppQueryTunnel agentQueryTunnel,
                           WorkflowQueryTunnel workflowQueryTunnel,
                           PlatformResourceQueryTunnel resourceQueryTunnel,
                           DashboardQueryTunnel dashboardQueryTunnel,
                           AgentEngineRuntimeGateway runtimeGateway) {
        this.agentQueryTunnel = agentQueryTunnel;
        this.workflowQueryTunnel = workflowQueryTunnel;
        this.resourceQueryTunnel = resourceQueryTunnel;
        this.dashboardQueryTunnel = dashboardQueryTunnel;
        this.runtimeGateway = runtimeGateway;
    }

    /**
     * 聚合查询指定空间的资产规模、无状态引擎节点分布与运行遥测指标。
     *
     * @param rawSpaceId 空间编码
     * @return 工作台总览大盘DTO
     */
    public SingleResponse<DashboardOverviewDTO> execute(String rawSpaceId) {
        String spaceId = StringUtils.defaultIfBlank(rawSpaceId, AdpConstants.DEFAULT_SPACE_ID);
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        qry.setPageNumber(0);
        qry.setPageSize(200);

        DashboardOverviewDTO dto = new DashboardOverviewDTO();
        dto.setSpaceId(spaceId);
        populateAssetCounts(dto, qry, spaceId);
        populateRunTelemetry(dto, spaceId);
        populateEngineStatus(dto);
        return SingleResponse.of(dto);
    }

    private void populateAssetCounts(DashboardOverviewDTO dto, ResourceListQry qry, String spaceId) {
        PageResultDTO<AgentAppDTO> agentPage = agentQueryTunnel.pageAgents(qry);
        List<AgentAppDTO> agents = agentPage.getContent() == null ? Collections.emptyList() : agentPage.getContent();
        long publishedCount = 0L;
        for (AgentAppDTO item : agents) {
            if (item.getStatus() == AgentStatusEnum.PUBLISHED) {
                publishedCount++;
            }
        }
        dto.setAgentTotal(agentPage.getTotal() == null ? (long) agents.size() : agentPage.getTotal());
        dto.setAgentPublished(publishedCount);
        dto.setWorkflowTotal((long) workflowQueryTunnel.listWorkflows(qry).size());
        dto.setModelTotal((long) resourceQueryTunnel.listLlmModels(qry).size());
        dto.setToolTotal((long) resourceQueryTunnel.listToolPlugins(qry).size());
        dto.setSkillTotal((long) resourceQueryTunnel.listSkillPackages(qry).size());
        dto.setKnowledgeDocTotal((long) resourceQueryTunnel.listKnowledgeDocs(qry).size());
        dto.setLightRagWorkspaceTotal((long) runtimeGateway.listLightRagWorkspaces(spaceId).size());
    }

    private void populateRunTelemetry(DashboardOverviewDTO dto, String spaceId) {
        List<RunRecordDTO> allRuns = dashboardQueryTunnel.listRunsBySpace(spaceId);
        if (CollectionUtils.isEmpty(allRuns)) {
            dto.setRunTotal(0L);
            dto.setRunSuccessCount(0L);
            dto.setSuccessRate(100.0D);
            dto.setAvgDurationMs(0L);
            dto.setEngineNodeHits(Collections.emptyMap());
            dto.setRecentRuns(Collections.emptyList());
            return;
        }

        long successCount = 0L;
        long totalDuration = 0L;
        Map<String, Long> nodeHits = new LinkedHashMap<>(8);
        for (RunRecordDTO run : allRuns) {
            if ("SUCCESS".equalsIgnoreCase(run.getStatus())) {
                successCount++;
            }
            if (run.getDurationMs() != null && run.getDurationMs() > 0L) {
                totalDuration += run.getDurationMs();
            }
            String nodeId = StringUtils.defaultIfBlank(run.getEngineNodeId(), "unknown");
            nodeHits.put(nodeId, nodeHits.getOrDefault(nodeId, 0L) + 1L);
        }

        long total = allRuns.size();
        double rate = Math.round((successCount * 1000.0D) / total) / 10.0D;
        dto.setRunTotal(total);
        dto.setRunSuccessCount(successCount);
        dto.setSuccessRate(rate);
        dto.setAvgDurationMs(totalDuration / total);
        dto.setEngineNodeHits(nodeHits);
        dto.setRecentRuns(allRuns.subList(0, Math.min(MAX_RECENT_RUNS, allRuns.size())));
    }

    private void populateEngineStatus(DashboardOverviewDTO dto) {
        Map<String, Object> health = runtimeGateway.checkHealth("dashboard_probe");
        dto.setActiveEngineNodeId(String.valueOf(health.getOrDefault("node_id", "unknown")));
        dto.setEngineStatus(String.valueOf(health.getOrDefault("status", "DOWN")));
    }
}
