package com.nantian.galaxy.lonewarrior.adp.biz.client.api;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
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

/**
 * 平台基础资源中心服务契约（管理工作空间、大模型、工具插件、技能包与知识库）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface PlatformResourceServiceI {

    /**
     * 创建或更新工作空间。
     *
     * @param cmd 空间保存参数
     * @return 保存后的空间详情
     */
    SingleResponse<SpaceDTO> saveSpace(SpaceSaveCmd cmd);

    /**
     * 查询工作空间列表。
     *
     * @param qry 查询条件
     * @return 空间列表
     */
    MultiResponse<SpaceDTO> listSpaces(ResourceListQry qry);

    /**
     * 创建或更新大模型配置。
     *
     * @param cmd 模型保存参数
     * @return 保存后的模型详情
     */
    SingleResponse<LlmModelDTO> saveLlmModel(LlmModelSaveCmd cmd);

    /**
     * 查询空间下的大模型列表。
     *
     * @param qry 查询过滤参数
     * @return 模型列表
     */
    MultiResponse<LlmModelDTO> listLlmModels(ResourceListQry qry);

    /**
     * 删除指定编码的大模型配置。
     *
     * @param modelCode 模型编码
     * @return 操作响应
     */
    Response removeLlmModel(String modelCode);

    /**
     * 创建或更新 API / MCP 工具插件。
     *
     * @param cmd 工具保存参数
     * @return 保存后的工具详情
     */
    SingleResponse<ToolPluginDTO> saveToolPlugin(ToolPluginSaveCmd cmd);

    /**
     * 查询空间下的工具与 MCP 插件列表。
     *
     * @param qry 查询过滤参数
     * @return 工具列表
     */
    MultiResponse<ToolPluginDTO> listToolPlugins(ResourceListQry qry);

    /**
     * 删除指定编码的工具插件。
     *
     * @param toolCode 工具编码
     * @return 操作响应
     */
    Response removeToolPlugin(String toolCode);

    /**
     * 创建或更新技能包（同步将 SKILL.md 落共享存储供无状态引擎读取）。
     *
     * @param cmd 技能保存参数
     * @return 保存后的技能包详情
     */
    SingleResponse<SkillPackageDTO> saveSkillPackage(SkillPackageSaveCmd cmd);

    /**
     * 查询空间下的技能包列表。
     *
     * @param qry 查询过滤参数
     * @return 技能包列表
     */
    MultiResponse<SkillPackageDTO> listSkillPackages(ResourceListQry qry);

    /**
     * 删除指定编码的技能包。
     *
     * @param skillCode 技能编码
     * @return 操作响应
     */
    Response removeSkillPackage(String skillCode);

    /**
     * 新增知识库文档条目。
     *
     * @param cmd 知识文档保存参数
     * @return 保存后的文档详情
     */
    SingleResponse<KnowledgeDocDTO> addKnowledgeDoc(KnowledgeDocSaveCmd cmd);

    /**
     * 查询空间下的知识库文档列表。
     *
     * @param qry 查询过滤参数
     * @return 知识文档列表
     */
    MultiResponse<KnowledgeDocDTO> listKnowledgeDocs(ResourceListQry qry);

    /**
     * 删除指定 ID 的知识库文档。
     *
     * @param docId 文档主键ID
     * @return 操作响应
     */
    Response removeKnowledgeDoc(Long docId);
}
