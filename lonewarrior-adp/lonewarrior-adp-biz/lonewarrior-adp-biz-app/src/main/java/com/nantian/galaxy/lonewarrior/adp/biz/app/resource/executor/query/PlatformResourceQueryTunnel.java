package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SpaceDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ToolPluginDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;

import java.util.List;

/**
 * 平台资源中心 CQRS 读操作查询通道接口（绕过 Domain Entity，由 Infrastructure 层闭环查 DO 转 DTO）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface PlatformResourceQueryTunnel {

    /**
     * 查询全部工作空间 DTO。
     *
     * @param qry 过滤参数
     * @return 空间DTO列表
     */
    List<SpaceDTO> listSpaces(ResourceListQry qry);

    /**
     * 查询空间下的大模型 DTO 列表。
     *
     * @param qry 过滤参数
     * @return 模型DTO列表
     */
    List<LlmModelDTO> listLlmModels(ResourceListQry qry);

    /**
     * 按模型编码集精确查询模型 DTO。
     *
     * @param modelCode 模型编码
     * @return 模型DTO，不存在返回 null
     */
    LlmModelDTO getLlmModelByCode(String modelCode);

    /**
     * 查询空间下的工具插件 DTO 列表。
     *
     * @param qry 过滤参数
     * @return 工具DTO列表
     */
    List<ToolPluginDTO> listToolPlugins(ResourceListQry qry);

    /**
     * 按编码集合批量获取工具插件 DTO。
     *
     * @param toolCodes 工具编码集合
     * @return 工具DTO列表
     */
    List<ToolPluginDTO> listToolPluginsByCodes(List<String> toolCodes);

    /**
     * 查询空间下的技能包 DTO 列表。
     *
     * @param qry 过滤参数
     * @return 技能包DTO列表
     */
    List<SkillPackageDTO> listSkillPackages(ResourceListQry qry);

    /**
     * 按编码集合批量获取技能包 DTO。
     *
     * @param skillCodes 技能编码集合
     * @return 技能包DTO列表
     */
    List<SkillPackageDTO> listSkillPackagesByCodes(List<String> skillCodes);

    /**
     * 查询空间下的知识库文档 DTO 列表。
     *
     * @param qry 过滤参数
     * @return 知识文档DTO列表
     */
    List<KnowledgeDocDTO> listKnowledgeDocs(ResourceListQry qry);

    /**
     * 按知识库分组编码集合批量查询知识文档 DTO。
     *
     * @param kbCodes 知识库分组编码列表
     * @return 知识文档DTO列表
     */
    List<KnowledgeDocDTO> listKnowledgeDocsByKbCodes(List<String> kbCodes);
}
