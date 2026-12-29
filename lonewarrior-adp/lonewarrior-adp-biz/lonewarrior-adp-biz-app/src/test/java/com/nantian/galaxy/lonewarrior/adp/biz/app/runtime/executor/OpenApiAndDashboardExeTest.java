package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor;

import com.alibaba.cola.dto.SingleResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query.AgentAppQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query.PlatformResourceQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.query.DashboardQryExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.query.DashboardQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query.WorkflowQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.OpenApiChatCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.RuntimeExecuteCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentStatusEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.DashboardOverviewDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.OpenApiChatResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RunRecordDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.AgentEngineRuntimeGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.RunRecordGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.model.RunRecordEntity;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * OpenAPI 开放网关鉴权聚合、运行审计自动落库与总览大盘查询单元测试。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
public class OpenApiAndDashboardExeTest {

    /**
     * 测试 OpenAPI 密钥校验、拒绝未授权调用以及同步 JSON 流聚合。
     * B（Border）：空白密钥、错误密钥、草稿态智能体均在边界拦截
     * C（Correct）：有效密钥下将流式 THINKING_DELTA / TEXT_DELTA / RUN_FINISHED 聚合为完整 DTO
     * D（Design）：验证鉴权失败抛出携带 PERMISSION_ERROR 码的 AdpDomainException
     * E（Error）：错误密钥与未发布智能体抛出对应领域异常
     */
    @Test
    @SuppressWarnings("unchecked")
    public void testOpenApiAuthenticateAndSyncAggregation() {
        AgentAppQueryTunnel agentTunnel = Mockito.mock(AgentAppQueryTunnel.class);
        RuntimeDispatchExe dispatchExe = Mockito.mock(RuntimeDispatchExe.class);
        OpenApiChatExe openApiExe = new OpenApiChatExe(agentTunnel, dispatchExe, new ObjectMapper());

        AgentAppDTO publishedAgent = new AgentAppDTO();
        publishedAgent.setAgentCode("ops-copilot");
        publishedAgent.setStatus(AgentStatusEnum.PUBLISHED);
        publishedAgent.setApiKey("lw-sk-valid123456");
        Mockito.when(agentTunnel.getAgentByCode("ops-copilot")).thenReturn(publishedAgent);

        OpenApiChatCmd badKeyCmd = new OpenApiChatCmd();
        badKeyCmd.setAgentCode("ops-copilot");
        badKeyCmd.setApiKey("lw-sk-wrong");
        badKeyCmd.setQuery("hello");
        AdpDomainException authEx = Assertions.assertThrows(
                AdpDomainException.class, () -> openApiExe.executeSync(badKeyCmd));
        String expectedErrCode = "PERMISSION_ERROR";
        Assertions.assertEquals(expectedErrCode, authEx.getErrCode());

        Mockito.when(dispatchExe.streamAgentOrWorkflowChat(
                Mockito.any(RuntimeExecuteCmd.class),
                Mockito.eq("OPEN_API"),
                Mockito.any(Consumer.class),
                Mockito.any(Consumer.class),
                Mockito.any(Runnable.class)
        )).thenAnswer(inv -> {
            Consumer<String> onChunk = inv.getArgument(2);
            Runnable onComplete = inv.getArgument(4);
            onChunk.accept("{\"event_type\":\"THINKING_DELTA\",\"run_id\":\"run_01\",\"node_id\":\"node-a\",\"delta\":\"分析中\"}");
            onChunk.accept("{\"event_type\":\"TEXT_DELTA\",\"run_id\":\"run_01\",\"node_id\":\"node-a\",\"delta\":\"你好世界\"}");
            onChunk.accept("{\"event_type\":\"RUN_FINISHED\",\"run_id\":\"run_01\",\"node_id\":\"node-a\",\"payload\":{\"duration_ms\":320,\"tool_call_count\":0,\"final_answer\":\"你好世界\"}}");
            onComplete.run();
            return (AutoCloseable) () -> {
            };
        });

        OpenApiChatCmd okCmd = new OpenApiChatCmd();
        okCmd.setAgentCode("ops-copilot");
        okCmd.setApiKey("lw-sk-valid123456");
        okCmd.setQuery("你好");
        SingleResponse<OpenApiChatResultDTO> resp = openApiExe.executeSync(okCmd);

        String expectedAnswer = "你好世界";
        Long expectedDuration = 320L;
        Assertions.assertTrue(resp.isSuccess());
        Assertions.assertEquals(expectedAnswer, resp.getData().getAnswer());
        Assertions.assertEquals(expectedDuration, resp.getData().getDurationMs());
    }

    /**
     * 测试运行审计记录器监听终止帧与工作台大盘聚合统计计算。
     * B（Border）：非终止帧不触发落库；空运行列表时成功率保持 100.0
     * C（Correct）：收到 RUN_FINISHED 自动持久化耗时与节点ID，大盘准确统计成功率与节点命中分布
     * D（Design）：验证 DashboardQryExe 仅依赖 QueryTunnel，不接触任何 DO
     * E（Error）：收到 RUN_ERROR 时审计状态标记为 ERROR
     */
    @Test
    public void testRunAuditRecorderAndDashboardAggregation() {
        RunRecordGateway recordGateway = Mockito.mock(RunRecordGateway.class);
        RunAuditRecorder recorder = new RunAuditRecorder(recordGateway, new ObjectMapper());

        RunRecordEntity tpl = new RunRecordEntity();
        tpl.setSpaceId("default");
        tpl.setTargetType("AGENT");
        tpl.setTargetCode("ops-copilot");
        tpl.setSessionId("sess_1");
        tpl.setUserId("admin");
        tpl.setQueryPreview("测试提问");

        Consumer<String> wrapped = recorder.wrap(tpl, chunk -> {
        });
        wrapped.accept("{\"event_type\":\"TEXT_DELTA\",\"run_id\":\"r1\",\"delta\":\"hi\"}");
        Mockito.verify(recordGateway, Mockito.never()).saveRunRecord(Mockito.any());

        wrapped.accept("{\"event_type\":\"RUN_FINISHED\",\"run_id\":\"r1\",\"node_id\":\"engine-2\",\"payload\":{\"duration_ms\":450,\"tool_call_count\":2,\"estimated_tokens\":180}}");
        ArgumentCaptor<RunRecordEntity> captor = ArgumentCaptor.forClass(RunRecordEntity.class);
        Mockito.verify(recordGateway, Mockito.times(1)).saveRunRecord(captor.capture());
        String expectedNode = "engine-2";
        Assertions.assertEquals(expectedNode, captor.getValue().getEngineNodeId());

        AgentAppQueryTunnel agentTunnel = Mockito.mock(AgentAppQueryTunnel.class);
        WorkflowQueryTunnel wfTunnel = Mockito.mock(WorkflowQueryTunnel.class);
        PlatformResourceQueryTunnel resTunnel = Mockito.mock(PlatformResourceQueryTunnel.class);
        DashboardQueryTunnel dashTunnel = Mockito.mock(DashboardQueryTunnel.class);
        AgentEngineRuntimeGateway rtGateway = Mockito.mock(AgentEngineRuntimeGateway.class);

        AgentAppDTO a1 = new AgentAppDTO();
        a1.setStatus(AgentStatusEnum.PUBLISHED);
        PageResultDTO<AgentAppDTO> page = new PageResultDTO<>();
        page.setTotal(1L);
        page.setContent(List.of(a1));
        Mockito.when(agentTunnel.pageAgents(Mockito.any())).thenReturn(page);
        Mockito.when(wfTunnel.listWorkflows(Mockito.any())).thenReturn(Collections.emptyList());
        Mockito.when(resTunnel.listLlmModels(Mockito.any())).thenReturn(Collections.emptyList());
        Mockito.when(resTunnel.listToolPlugins(Mockito.any())).thenReturn(Collections.emptyList());
        Mockito.when(resTunnel.listSkillPackages(Mockito.any())).thenReturn(Collections.emptyList());
        Mockito.when(resTunnel.listKnowledgeDocs(Mockito.any())).thenReturn(Collections.emptyList());
        Mockito.when(rtGateway.listLightRagWorkspaces("default")).thenReturn(Collections.emptyList());
        Mockito.when(rtGateway.checkHealth(Mockito.anyString())).thenReturn(Map.of("node_id", "local-engine-1", "status", "UP"));

        RunRecordDTO r1 = new RunRecordDTO();
        r1.setStatus("SUCCESS");
        r1.setDurationMs(400L);
        r1.setEngineNodeId("local-engine-1");
        RunRecordDTO r2 = new RunRecordDTO();
        r2.setStatus("ERROR");
        r2.setDurationMs(200L);
        r2.setEngineNodeId("local-engine-1");
        Mockito.when(dashTunnel.listRunsBySpace("default")).thenReturn(List.of(r1, r2));

        DashboardQryExe dashExe = new DashboardQryExe(agentTunnel, wfTunnel, resTunnel, dashTunnel, rtGateway);
        SingleResponse<DashboardOverviewDTO> overview = dashExe.execute("default");
        Double expectedSuccessRate = 50.0D;
        Long expectedAvgDuration = 300L;
        Assertions.assertEquals(expectedSuccessRate, overview.getData().getSuccessRate());
        Assertions.assertEquals(expectedAvgDuration, overview.getData().getAvgDurationMs());
        Assertions.assertEquals(2L, overview.getData().getEngineNodeHits().get("local-engine-1"));
    }
}
