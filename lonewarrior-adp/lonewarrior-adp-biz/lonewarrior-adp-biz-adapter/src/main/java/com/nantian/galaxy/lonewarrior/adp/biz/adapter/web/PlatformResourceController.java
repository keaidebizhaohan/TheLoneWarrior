package com.nantian.galaxy.lonewarrior.adp.biz.adapter.web;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台资源中心 HTTP 控制器（管理空间、模型、工具插件、技能包与知识库，不含业务逻辑）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Tag(name = "平台基础资源管理")
@RestController
@RequestMapping("/api/adp")
public class PlatformResourceController {

    private final PlatformResourceServiceI resourceService;

    public PlatformResourceController(PlatformResourceServiceI resourceService) {
        this.resourceService = resourceService;
    }

    @Operation(summary = "获取工作空间列表")
    @GetMapping("/spaces")
    public MultiResponse<SpaceDTO> listSpaces() {
        return resourceService.listSpaces(new ResourceListQry());
    }

    @Operation(summary = "创建或更新工作空间")
    @PostMapping("/spaces")
    public SingleResponse<SpaceDTO> saveSpace(@Valid @RequestBody SpaceSaveCmd cmd) {
        return resourceService.saveSpace(cmd);
    }

    @Operation(summary = "获取大模型列表")
    @GetMapping("/models")
    public MultiResponse<LlmModelDTO> listModels(@RequestParam(required = false) String spaceId) {
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        return resourceService.listLlmModels(qry);
    }

    @Operation(summary = "保存大模型配置")
    @PostMapping("/models")
    public SingleResponse<LlmModelDTO> saveModel(@Valid @RequestBody LlmModelSaveCmd cmd) {
        return resourceService.saveLlmModel(cmd);
    }

    @Operation(summary = "删除大模型配置")
    @DeleteMapping("/models/{modelCode}")
    public Response removeModel(@PathVariable String modelCode) {
        return resourceService.removeLlmModel(modelCode);
    }

    @Operation(summary = "获取工具与MCP插件列表")
    @GetMapping("/tools")
    public MultiResponse<ToolPluginDTO> listTools(@RequestParam(required = false) String spaceId) {
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        return resourceService.listToolPlugins(qry);
    }

    @Operation(summary = "保存工具或MCP插件")
    @PostMapping("/tools")
    public SingleResponse<ToolPluginDTO> saveTool(@Valid @RequestBody ToolPluginSaveCmd cmd) {
        return resourceService.saveToolPlugin(cmd);
    }

    @Operation(summary = "删除工具或MCP插件")
    @DeleteMapping("/tools/{toolCode}")
    public Response removeTool(@PathVariable String toolCode) {
        return resourceService.removeToolPlugin(toolCode);
    }

    @Operation(summary = "获取技能包列表")
    @GetMapping("/skills")
    public MultiResponse<SkillPackageDTO> listSkills(@RequestParam(required = false) String spaceId) {
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        return resourceService.listSkillPackages(qry);
    }

    @Operation(summary = "保存技能包")
    @PostMapping("/skills")
    public SingleResponse<SkillPackageDTO> saveSkill(@Valid @RequestBody SkillPackageSaveCmd cmd) {
        return resourceService.saveSkillPackage(cmd);
    }

    @Operation(summary = "删除技能包")
    @DeleteMapping("/skills/{skillCode}")
    public Response removeSkill(@PathVariable String skillCode) {
        return resourceService.removeSkillPackage(skillCode);
    }

    @Operation(summary = "获取知识库文档列表")
    @GetMapping("/knowledge-docs")
    public MultiResponse<KnowledgeDocDTO> listKnowledgeDocs(@RequestParam(required = false) String spaceId) {
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        return resourceService.listKnowledgeDocs(qry);
    }

    @Operation(summary = "新增知识库文档")
    @PostMapping("/knowledge-docs")
    public SingleResponse<KnowledgeDocDTO> addKnowledgeDoc(@Valid @RequestBody KnowledgeDocSaveCmd cmd) {
        return resourceService.addKnowledgeDoc(cmd);
    }

    @Operation(summary = "删除知识库文档")
    @DeleteMapping("/knowledge-docs/{docId}")
    public Response removeKnowledgeDoc(@PathVariable Long docId) {
        return resourceService.removeKnowledgeDoc(docId);
    }
}
