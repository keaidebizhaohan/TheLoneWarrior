package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor;

import com.alibaba.cola.dto.SingleResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query.AgentAppQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.assembler.PlatformResourceAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query.PlatformResourceQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query.WorkflowQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RuntimeInspectionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway.PlatformResourceGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.KnowledgeDocEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SkillPackageEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.AgentEngineRuntimeGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.RunRecordGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 运行态调度执行器核心新增能力单元测试。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
public class RuntimeDispatchExeTest {

    /**
     * 测试上传 Skill ZIP 后的解析、目录树序列化与落库流程。
     * B（Border）：空白 skillCode 触发参数校验异常
     * C（Correct）：正常解压返回 SKILL.md 与文件树并调用网关保存
     * D（Design）：验证 App 层不触碰 DO，只通过 Gateway 与 Assembler 完成转换
     * E（Error）：非法空 skillCode 抛出 ErrorException
     */
    @Test
    public void testUploadSkillZipAndValidation() {
        AgentAppQueryTunnel agentTunnel = Mockito.mock(AgentAppQueryTunnel.class);
        PlatformResourceQueryTunnel resourceTunnel = Mockito.mock(PlatformResourceQueryTunnel.class);
        PlatformResourceGateway resourceGateway = Mockito.mock(PlatformResourceGateway.class);
        PlatformResourceAssembler resourceAssembler = Mockito.mock(PlatformResourceAssembler.class);
        WorkflowQueryTunnel workflowTunnel = Mockito.mock(WorkflowQueryTunnel.class);
        AgentEngineRuntimeGateway runtimeGateway = Mockito.mock(AgentEngineRuntimeGateway.class);

        ObjectMapper mapper = new ObjectMapper();
        RunAuditRecorder auditRecorder = new RunAuditRecorder(Mockito.mock(RunRecordGateway.class), mapper);
        RuntimeDispatchExe exe = new RuntimeDispatchExe(
                agentTunnel,
                resourceTunnel,
                resourceGateway,
                resourceAssembler,
                workflowTunnel,
                runtimeGateway,
                auditRecorder,
                mapper
        );

        Assertions.assertThrows(
                ErrorException.class,
                () -> exe.uploadSkillZip("default", " ", "demo", "", "demo.zip", new byte[]{1})
        );

        Map<String, Object> extracted = new HashMap<>(4);
        extracted.put("skill_markdown", "# Demo Skill");
        extracted.put("file_tree", List.of("demo/SKILL.md", "demo/scripts/run.py"));
        Mockito.when(runtimeGateway.uploadSkillZip(
                Mockito.eq("demo-skill"),
                Mockito.eq("demo.zip"),
                Mockito.any(byte[].class)
        )).thenReturn(extracted);

        Mockito.when(resourceGateway.saveSkillPackage(Mockito.any(SkillPackageEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SkillPackageDTO expectedDto = new SkillPackageDTO();
        expectedDto.setSkillCode("demo-skill");
        expectedDto.setSkillMarkdown("# Demo Skill");
        expectedDto.setFileTreeJson("[\"demo/SKILL.md\",\"demo/scripts/run.py\"]");
        Mockito.when(resourceAssembler.toDTO(Mockito.any(SkillPackageEntity.class))).thenReturn(expectedDto);

        SingleResponse<SkillPackageDTO> resp = exe.uploadSkillZip(
                "default", "demo-skill", "演示技能", "说明", "demo.zip", new byte[]{1, 2});

        Assertions.assertTrue(resp.isSuccess());
        Assertions.assertEquals("demo-skill", resp.getData().getSkillCode());
        Assertions.assertEquals("# Demo Skill", resp.getData().getSkillMarkdown());
        Mockito.verify(resourceGateway, Mockito.times(1)).saveSkillPackage(Mockito.any(SkillPackageEntity.class));
    }

    /**
     * 测试查询会话历史消息时对边界 limit 参数的约束。
     * B（Border）：传入超过上限 500 的 limit 被钳制为 500；传入 0 回退为 100
     * C（Correct）：返回外部引擎历史消息列表
     * D（Design）：验证会话消息通过 RuntimeInspectionDTO.sessionMessages 返回
     * E（Error）：无
     */
    @Test
    public void testListSessionMessagesLimitClamping() {
        AgentAppQueryTunnel agentTunnel = Mockito.mock(AgentAppQueryTunnel.class);
        PlatformResourceQueryTunnel resourceTunnel = Mockito.mock(PlatformResourceQueryTunnel.class);
        PlatformResourceGateway resourceGateway = Mockito.mock(PlatformResourceGateway.class);
        PlatformResourceAssembler resourceAssembler = Mockito.mock(PlatformResourceAssembler.class);
        WorkflowQueryTunnel workflowTunnel = Mockito.mock(WorkflowQueryTunnel.class);
        AgentEngineRuntimeGateway runtimeGateway = Mockito.mock(AgentEngineRuntimeGateway.class);

        ObjectMapper mapper = new ObjectMapper();
        RunAuditRecorder auditRecorder = new RunAuditRecorder(Mockito.mock(RunRecordGateway.class), mapper);
        RuntimeDispatchExe exe = new RuntimeDispatchExe(
                agentTunnel,
                resourceTunnel,
                resourceGateway,
                resourceAssembler,
                workflowTunnel,
                runtimeGateway,
                auditRecorder,
                mapper
        );

        Map<String, Object> msg = new HashMap<>(4);
        msg.put("role", "user");
        msg.put("content", "你好");
        Mockito.when(runtimeGateway.listSessionMessages("sess-1", 500))
                .thenReturn(Collections.singletonList(msg));
        Mockito.when(runtimeGateway.listSessionMessages("sess-2", 100))
                .thenReturn(Collections.emptyList());

        SingleResponse<RuntimeInspectionDTO> respLarge = exe.listSessionMessages("sess-1", 9999);
        SingleResponse<RuntimeInspectionDTO> respZero = exe.listSessionMessages("sess-2", 0);

        Assertions.assertEquals(1, respLarge.getData().getSessionMessages().size());
        Assertions.assertEquals(0, respZero.getData().getSessionMessages().size());
        Mockito.verify(runtimeGateway).listSessionMessages("sess-1", 500);
        Mockito.verify(runtimeGateway).listSessionMessages("sess-2", 100);
    }

    /**
     * 测试上传本地 Markdown 知识文档自动提取标题入库及可选同步建图。
     * B（Border）：空字节文件与空白正文触发参数校验拒绝
     * C（Correct）：Markdown 一级标题被自动提取为文档标题并触发 LightRAG 入库
     * D（Design）：验证通过 PlatformResourceGateway 与 Assembler 完成持久化
     * E（Error）：空 kbCode 抛出 ErrorException
     */
    @Test
    public void testUploadKnowledgeFileAndAutoIndex() {
        AgentAppQueryTunnel agentTunnel = Mockito.mock(AgentAppQueryTunnel.class);
        PlatformResourceQueryTunnel resourceTunnel = Mockito.mock(PlatformResourceQueryTunnel.class);
        PlatformResourceGateway resourceGateway = Mockito.mock(PlatformResourceGateway.class);
        PlatformResourceAssembler resourceAssembler = Mockito.mock(PlatformResourceAssembler.class);
        WorkflowQueryTunnel workflowTunnel = Mockito.mock(WorkflowQueryTunnel.class);
        AgentEngineRuntimeGateway runtimeGateway = Mockito.mock(AgentEngineRuntimeGateway.class);
        ObjectMapper mapper = new ObjectMapper();
        RunAuditRecorder auditRecorder = new RunAuditRecorder(Mockito.mock(RunRecordGateway.class), mapper);

        RuntimeDispatchExe exe = new RuntimeDispatchExe(
                agentTunnel, resourceTunnel, resourceGateway, resourceAssembler,
                workflowTunnel, runtimeGateway, auditRecorder, mapper
        );

        Assertions.assertThrows(ErrorException.class,
                () -> exe.uploadKnowledgeFile("default", "", "tag", false, null, "a.md", new byte[]{1}));
        Assertions.assertThrows(ErrorException.class,
                () -> exe.uploadKnowledgeFile("default", "kb-1", "tag", false, null, "a.md", new byte[0]));

        Mockito.when(resourceGateway.saveKnowledgeDoc(Mockito.any(KnowledgeDocEntity.class)))
                .thenAnswer(inv -> {
                    KnowledgeDocEntity saved = inv.getArgument(0);
                    saved.setId(99L);
                    return saved;
                });
        Mockito.when(resourceAssembler.toDTO(Mockito.any(KnowledgeDocEntity.class)))
                .thenAnswer(inv -> {
                    KnowledgeDocEntity src = inv.getArgument(0);
                    KnowledgeDocDTO dto = new KnowledgeDocDTO();
                    dto.setId(src.getId());
                    dto.setKbCode(src.getKbCode());
                    dto.setTitle(src.getTitle());
                    return dto;
                });

        byte[] mdBytes = "# 高可用网关路由指南\n一致性哈希保障会话亲和。".getBytes(StandardCharsets.UTF_8);
        SingleResponse<KnowledgeDocDTO> resp = exe.uploadKnowledgeFile(
                "default", "arch-spec", "gateway", Boolean.TRUE, "mock-local", "guide.md", mdBytes);

        String expectedTitle = "高可用网关路由指南";
        Assertions.assertTrue(resp.isSuccess());
        Assertions.assertEquals(expectedTitle, resp.getData().getTitle());
        Mockito.verify(runtimeGateway, Mockito.times(1)).insertLightRagDocument(Mockito.anyString());
    }
}
