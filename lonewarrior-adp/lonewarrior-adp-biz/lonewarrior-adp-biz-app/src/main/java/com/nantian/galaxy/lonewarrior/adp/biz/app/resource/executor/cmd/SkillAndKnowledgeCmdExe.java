package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.assembler.PlatformResourceAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.KnowledgeDocSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.SkillPackageSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway.PlatformResourceGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.KnowledgeDocEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SkillPackageEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.AgentEngineRuntimeGateway;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 技能包与知识库文档写命令执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class SkillAndKnowledgeCmdExe {

    private final PlatformResourceAssembler assembler;
    private final PlatformResourceGateway gateway;
    private final AgentEngineRuntimeGateway runtimeGateway;

    public SkillAndKnowledgeCmdExe(PlatformResourceAssembler assembler,
                                   PlatformResourceGateway gateway,
                                   AgentEngineRuntimeGateway runtimeGateway) {
        this.assembler = assembler;
        this.gateway = gateway;
        this.runtimeGateway = runtimeGateway;
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<SkillPackageDTO> executeSaveSkill(SkillPackageSaveCmd cmd) {
        SkillPackageEntity entity = assembler.toEntity(cmd);
        entity.validateAndNormalize();
        SkillPackageEntity saved = gateway.saveSkillPackage(entity);
        // 同步物化 SKILL.md 到共享存储 /skills/<skillCode>/，保证沙箱可只读挂载。
        runtimeGateway.syncSkillMarkdown(saved.getSkillCode(), saved.getSkillMarkdown());
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public Response executeRemoveSkill(String skillCode) {
        gateway.deleteSkillPackageByCode(skillCode);
        return Response.buildSuccess();
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<KnowledgeDocDTO> executeAddKnowledgeDoc(KnowledgeDocSaveCmd cmd) {
        KnowledgeDocEntity entity = assembler.toEntity(cmd);
        entity.normalize();
        KnowledgeDocEntity saved = gateway.saveKnowledgeDoc(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public Response executeRemoveKnowledgeDoc(Long docId) {
        gateway.deleteKnowledgeDocById(docId);
        return Response.buildSuccess();
    }
}
