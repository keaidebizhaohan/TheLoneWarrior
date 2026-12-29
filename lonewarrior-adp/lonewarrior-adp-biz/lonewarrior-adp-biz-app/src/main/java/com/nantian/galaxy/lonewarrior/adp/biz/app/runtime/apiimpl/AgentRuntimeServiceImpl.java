package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.apiimpl;

import com.alibaba.cola.catchlog.CatchAndLog;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.OpenApiChatExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.RuntimeDispatchExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.query.DashboardQryExe;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.AgentRuntimeServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LightRagOperateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.OpenApiChatCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.RuntimeExecuteCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.DashboardOverviewDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.OpenApiChatResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RuntimeInspectionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.springframework.stereotype.Service;

import java.util.function.Consumer;

/**
 * 运行态调度服务路由器实现。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Service
@CatchAndLog
public class AgentRuntimeServiceImpl implements AgentRuntimeServiceI {

    private final RuntimeDispatchExe dispatchExe;
    private final DashboardQryExe dashboardQryExe;
    private final OpenApiChatExe openApiChatExe;

    public AgentRuntimeServiceImpl(RuntimeDispatchExe dispatchExe,
                                   DashboardQryExe dashboardQryExe,
                                   OpenApiChatExe openApiChatExe) {
        this.dispatchExe = dispatchExe;
        this.dashboardQryExe = dashboardQryExe;
        this.openApiChatExe = openApiChatExe;
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> inspectEngineHealth(String sessionId) {
        return dispatchExe.inspectHealth(sessionId);
    }

    @Override
    public Response stopRun(RuntimeExecuteCmd cmd) {
        return dispatchExe.stopRun(cmd);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> debugTool(RuntimeExecuteCmd cmd) {
        return dispatchExe.debugTool(cmd);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> listSandboxFiles(ResourceListQry qry) {
        return dispatchExe.listSandboxFiles(qry);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> inspectLongTermMemory(ResourceListQry qry) {
        return dispatchExe.inspectMemory(qry);
    }

    @Override
    public Response ingestLongTermMemory(RuntimeExecuteCmd cmd) {
        return dispatchExe.ingestMemory(cmd);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> syncKnowledgeToLightRag(LightRagOperateCmd cmd) {
        return dispatchExe.syncLightRag(cmd);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> queryLightRag(LightRagOperateCmd cmd) {
        return dispatchExe.queryLightRag(cmd);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> listLightRagWorkspaces(String spaceId) {
        return dispatchExe.listLightRagWorkspaces(spaceId);
    }

    @Override
    public AutoCloseable streamAgentChat(RuntimeExecuteCmd cmd,
                                         Consumer<String> chunkConsumer,
                                         Consumer<Throwable> errorConsumer,
                                         Runnable completeCallback) {
        return dispatchExe.streamAgentOrWorkflowChat(cmd, chunkConsumer, errorConsumer, completeCallback);
    }

    @Override
    public AutoCloseable streamWorkflowRun(RuntimeExecuteCmd cmd,
                                           Consumer<String> chunkConsumer,
                                           Consumer<Throwable> errorConsumer,
                                           Runnable completeCallback) {
        return dispatchExe.streamWorkflowRun(cmd, chunkConsumer, errorConsumer, completeCallback);
    }

    @Override
    public AutoCloseable streamApprovalDecision(RuntimeExecuteCmd cmd,
                                                Consumer<String> chunkConsumer,
                                                Consumer<Throwable> errorConsumer,
                                                Runnable completeCallback) {
        return dispatchExe.streamApprovalDecision(cmd, chunkConsumer, errorConsumer, completeCallback);
    }

    @Override
    public AutoCloseable reconnectStream(String sessionId,
                                         String runId,
                                         Integer afterSequence,
                                         Consumer<String> chunkConsumer,
                                         Consumer<Throwable> errorConsumer,
                                         Runnable completeCallback) {
        return dispatchExe.reconnectStream(
                sessionId, runId, afterSequence, chunkConsumer, errorConsumer, completeCallback);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> uploadSandboxFile(String agentCode,
                                                                  String userId,
                                                                  String sessionId,
                                                                  String fileName,
                                                                  byte[] content) {
        return dispatchExe.uploadSandboxFile(agentCode, userId, sessionId, fileName, content);
    }

    @Override
    public byte[] downloadSandboxFile(String agentCode, String userId, String sessionId, String filePath) {
        return dispatchExe.downloadSandboxFile(agentCode, userId, sessionId, filePath);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> listSessionMessages(String sessionId, Integer limit) {
        return dispatchExe.listSessionMessages(sessionId, limit);
    }

    @Override
    public SingleResponse<SkillPackageDTO> uploadSkillZip(String spaceId,
                                                          String skillCode,
                                                          String name,
                                                          String description,
                                                          String fileName,
                                                          byte[] zipBytes) {
        return dispatchExe.uploadSkillZip(spaceId, skillCode, name, description, fileName, zipBytes);
    }

    @Override
    public SingleResponse<DashboardOverviewDTO> getDashboardOverview(String spaceId) {
        return dashboardQryExe.execute(spaceId);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> pingLlmModel(String modelCode) {
        return dispatchExe.pingLlmModel(modelCode);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> getLightRagGraph(String spaceId, String kbCode, Integer maxNodes) {
        return dispatchExe.getLightRagGraph(spaceId, kbCode, maxNodes);
    }

    @Override
    public SingleResponse<RuntimeInspectionDTO> previewSandboxFile(String agentCode,
                                                                   String userId,
                                                                   String sessionId,
                                                                   String filePath) {
        return dispatchExe.previewSandboxFile(agentCode, userId, sessionId, filePath);
    }

    @Override
    public SingleResponse<KnowledgeDocDTO> uploadKnowledgeFile(String spaceId,
                                                               String kbCode,
                                                               String tags,
                                                               Boolean autoIndex,
                                                               String modelCode,
                                                               String fileName,
                                                               byte[] fileBytes) {
        return dispatchExe.uploadKnowledgeFile(spaceId, kbCode, tags, autoIndex, modelCode, fileName, fileBytes);
    }

    @Override
    public SingleResponse<OpenApiChatResultDTO> executeOpenApiSyncChat(OpenApiChatCmd cmd) {
        return openApiChatExe.executeSync(cmd);
    }

    @Override
    public AutoCloseable streamOpenApiChat(OpenApiChatCmd cmd,
                                           Consumer<String> chunkConsumer,
                                           Consumer<Throwable> errorConsumer,
                                           Runnable completeCallback) {
        return openApiChatExe.executeStream(cmd, chunkConsumer, errorConsumer, completeCallback);
    }
}
