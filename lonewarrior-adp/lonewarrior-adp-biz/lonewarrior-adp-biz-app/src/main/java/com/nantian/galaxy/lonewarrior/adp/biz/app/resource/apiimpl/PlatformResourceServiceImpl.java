package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.apiimpl;

import com.alibaba.cola.catchlog.CatchAndLog;
import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd.LlmModelCmdExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd.SkillAndKnowledgeCmdExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd.SpaceSaveCmdExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd.ToolPluginCmdExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query.PlatformResourceListQryExe;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.PlatformResourceServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.KnowledgeDocSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LlmModelSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.SkillPackageSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.SpaceSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ToolPluginSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SpaceDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ToolPluginDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.springframework.stereotype.Service;

/**
 * 平台基础资源服务路由器实现（严格遵守 ServiceImpl 仅做 1:1 转发给 Executor 的 COLA 规范）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Service
@CatchAndLog
public class PlatformResourceServiceImpl implements PlatformResourceServiceI {

    private final SpaceSaveCmdExe spaceSaveCmdExe;
    private final LlmModelCmdExe llmModelCmdExe;
    private final ToolPluginCmdExe toolPluginCmdExe;
    private final SkillAndKnowledgeCmdExe skillAndKnowledgeCmdExe;
    private final PlatformResourceListQryExe listQryExe;

    public PlatformResourceServiceImpl(SpaceSaveCmdExe spaceSaveCmdExe,
                                       LlmModelCmdExe llmModelCmdExe,
                                       ToolPluginCmdExe toolPluginCmdExe,
                                       SkillAndKnowledgeCmdExe skillAndKnowledgeCmdExe,
                                       PlatformResourceListQryExe listQryExe) {
        this.spaceSaveCmdExe = spaceSaveCmdExe;
        this.llmModelCmdExe = llmModelCmdExe;
        this.toolPluginCmdExe = toolPluginCmdExe;
        this.skillAndKnowledgeCmdExe = skillAndKnowledgeCmdExe;
        this.listQryExe = listQryExe;
    }

    @Override
    public SingleResponse<SpaceDTO> saveSpace(SpaceSaveCmd cmd) {
        return spaceSaveCmdExe.execute(cmd);
    }

    @Override
    public MultiResponse<SpaceDTO> listSpaces(ResourceListQry qry) {
        return listQryExe.listSpaces(qry);
    }

    @Override
    public SingleResponse<LlmModelDTO> saveLlmModel(LlmModelSaveCmd cmd) {
        return llmModelCmdExe.executeSave(cmd);
    }

    @Override
    public MultiResponse<LlmModelDTO> listLlmModels(ResourceListQry qry) {
        return listQryExe.listLlmModels(qry);
    }

    @Override
    public Response removeLlmModel(String modelCode) {
        return llmModelCmdExe.executeRemove(modelCode);
    }

    @Override
    public SingleResponse<ToolPluginDTO> saveToolPlugin(ToolPluginSaveCmd cmd) {
        return toolPluginCmdExe.executeSave(cmd);
    }

    @Override
    public MultiResponse<ToolPluginDTO> listToolPlugins(ResourceListQry qry) {
        return listQryExe.listToolPlugins(qry);
    }

    @Override
    public Response removeToolPlugin(String toolCode) {
        return toolPluginCmdExe.executeRemove(toolCode);
    }

    @Override
    public SingleResponse<SkillPackageDTO> saveSkillPackage(SkillPackageSaveCmd cmd) {
        return skillAndKnowledgeCmdExe.executeSaveSkill(cmd);
    }

    @Override
    public MultiResponse<SkillPackageDTO> listSkillPackages(ResourceListQry qry) {
        return listQryExe.listSkillPackages(qry);
    }

    @Override
    public Response removeSkillPackage(String skillCode) {
        return skillAndKnowledgeCmdExe.executeRemoveSkill(skillCode);
    }

    @Override
    public SingleResponse<KnowledgeDocDTO> addKnowledgeDoc(KnowledgeDocSaveCmd cmd) {
        return skillAndKnowledgeCmdExe.executeAddKnowledgeDoc(cmd);
    }

    @Override
    public MultiResponse<KnowledgeDocDTO> listKnowledgeDocs(ResourceListQry qry) {
        return listQryExe.listKnowledgeDocs(qry);
    }

    @Override
    public Response removeKnowledgeDoc(Long docId) {
        return skillAndKnowledgeCmdExe.executeRemoveKnowledgeDoc(docId);
    }
}
