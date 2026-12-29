package com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * 智能体领域实体充血规则单元测试。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public class AgentAppEntityTest {

    /**
     * 测试智能体配置校验与发布生命周期规则。
     * B（Border）：空 JSON 数组与 null 布尔开关自动填充边界默认值
     * C（Correct）：正常配置 REACT_AGENT 并执行 publish/offline 状态切换
     * D（Design）：验证领域层纯 JDK 充血实体行为与状态机设计一致
     * E（Error）：WORKFLOW_AGENT 未绑定 workflowCode 时抛出 AdpDomainException
     */
    @Test
    public void testValidateAndPublishLifecycle() {
        AgentAppEntity entity = new AgentAppEntity();
        entity.setAgentCode("fin-bot");
        entity.setName("金融助手");
        entity.setAgentType("REACT_AGENT");
        entity.setModelCode("qwen-plus");

        entity.validateAndNormalize();
        String expectedDraftStatus = "DRAFT";
        String expectedEmptyArray = "[]";
        Assertions.assertEquals(expectedDraftStatus, entity.getStatus());
        Assertions.assertEquals(expectedEmptyArray, entity.getToolCodesJson());
        Assertions.assertEquals(Boolean.TRUE, entity.getSandboxEnabled());

        entity.publish();
        String expectedPublishedStatus = "PUBLISHED";
        String expectedKeyPrefix = "lw-sk-";
        Assertions.assertEquals(expectedPublishedStatus, entity.getStatus());
        Assertions.assertNotNull(entity.getApiKey());
        Assertions.assertTrue(entity.getApiKey().startsWith(expectedKeyPrefix));

        String firstKey = entity.getApiKey();
        entity.rotateApiKey();
        Assertions.assertNotEquals(firstKey, entity.getApiKey());

        entity.offline();
        String expectedOfflineStatus = "OFFLINE";
        Assertions.assertEquals(expectedOfflineStatus, entity.getStatus());

        AgentAppEntity invalidWorkflowAgent = new AgentAppEntity();
        invalidWorkflowAgent.setAgentCode("wf-bot");
        invalidWorkflowAgent.setAgentType("WORKFLOW_AGENT");
        Assertions.assertThrows(AdpDomainException.class, invalidWorkflowAgent::validateAndNormalize);
    }
}
