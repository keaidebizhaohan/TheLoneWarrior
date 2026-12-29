package com.nantian.galaxy.lonewarrior.adp.biz.start;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.AgentAppServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.PlatformResourceServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.WorkflowServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionCreateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionModifyCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LlmModelSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * COLA 全链路集成单元测试（验证 MapStruct 组装/转换、JPA 审计持久化、CQRS 读写分离通道与种子资产）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@SpringBootTest
@ActiveProfiles("test")
public class LoneWarriorAdpApplicationTest {

    @Autowired
    private PlatformResourceServiceI resourceService;

    @Autowired
    private WorkflowServiceI workflowService;

    @Autowired
    private AgentAppServiceI agentAppService;

    /**
     * 测试完整 COLA Command 写链路与 CQRS Query 读链路。
     * B（Border）：页码 0 分页边界与新建会话自动生成 16 位指纹 sessionCode
     * C（Correct）：保存模型、查询种子工作流、分页查询智能体、新建粘性会话
     * D（Design）：验证 Cmd -> Entity -> DO 与 Qry -> DO -> DTO 两条链路及 JPA @CreatedDate 审计
     * E（Error）：无
     */
    @Test
    public void testColaCommandAndQueryFullPipeline() {
        LlmModelSaveCmd modelCmd = new LlmModelSaveCmd();
        modelCmd.setSpaceId("default");
        modelCmd.setModelCode("deepseek-r1-test");
        modelCmd.setName("DeepSeek R1 测试模型");
        modelCmd.setProvider("DEEPSEEK");
        modelCmd.setModelName("deepseek-reasoner");
        modelCmd.setBaseUrl("https://api.deepseek.com/v1");

        SingleResponse<LlmModelDTO> savedModel = resourceService.saveLlmModel(modelCmd);
        String expectedModelCode = "deepseek-r1-test";
        Assertions.assertTrue(savedModel.isSuccess());
        Assertions.assertEquals(expectedModelCode, savedModel.getData().getModelCode());

        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId("default");
        MultiResponse<LlmModelDTO> models = resourceService.listLlmModels(qry);
        Assertions.assertTrue(models.getData().size() >= 2);
        Assertions.assertNotNull(models.getData().get(0).getUpdatedAt());

        SingleResponse<WorkflowDTO> wfResp = workflowService.getWorkflowByCode("credit_eval_flow");
        Assertions.assertTrue(wfResp.isSuccess());
        Assertions.assertTrue(wfResp.getData().getDagDslJson().contains("code_sandbox"));

        SingleResponse<PageResultDTO<AgentAppDTO>> agentPage = agentAppService.pageAgentApps(qry);
        Long expectedMinTotal = 1L;
        Assertions.assertTrue(agentPage.getData().getTotal() >= expectedMinTotal);

        ChatSessionCreateCmd sessionCmd = new ChatSessionCreateCmd();
        sessionCmd.setSpaceId("default");
        sessionCmd.setAgentCode("ops-copilot");
        sessionCmd.setUserId("admin");
        sessionCmd.setTitle("架构回归测试会话");
        SingleResponse<ChatSessionDTO> createdSession = agentAppService.createChatSession(sessionCmd);
        Assertions.assertTrue(createdSession.getData().getSessionCode().startsWith("sess_"));

        ChatSessionModifyCmd modifyCmd = new ChatSessionModifyCmd();
        modifyCmd.setSessionCode(createdSession.getData().getSessionCode());
        modifyCmd.setTitle("已置顶核心分析会话");
        modifyCmd.setPinned(Boolean.TRUE);
        SingleResponse<ChatSessionDTO> modifiedSession = agentAppService.modifyChatSession(modifyCmd);
        String expectedTitle = "已置顶核心分析会话";
        Assertions.assertEquals(expectedTitle, modifiedSession.getData().getTitle());
        Assertions.assertEquals(Boolean.TRUE, modifiedSession.getData().getPinned());

        SingleResponse<AgentAppDTO> rotatedAgent = agentAppService.rotateAgentApiKey("ops-copilot");
        String expectedKeyPrefix = "lw-sk-";
        Assertions.assertTrue(rotatedAgent.getData().getApiKey().startsWith(expectedKeyPrefix));

        // 验证逻辑删除后使用相同唯一编码重新保存不会触发唯一索引冲突
        resourceService.removeLlmModel("deepseek-r1-test");
        SingleResponse<LlmModelDTO> recreatedModel = resourceService.saveLlmModel(modelCmd);
        Assertions.assertTrue(recreatedModel.isSuccess());
    }
}
