package com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.KnowledgeDocEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.LlmModelEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SkillPackageEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SpaceEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.ToolPluginEntity;

/**
 * 平台资源中心领域防腐层网关接口（仅定义写与核心实体获取契约）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface PlatformResourceGateway {

    /**
     * 保存工作空间实体。
     *
     * @param entity 空间领域实体
     * @return 持久化后的空间实体
     */
    SpaceEntity saveSpace(SpaceEntity entity);

    /**
     * 保存大模型配置实体。
     *
     * @param entity 模型领域实体
     * @return 持久化后的模型实体
     */
    LlmModelEntity saveLlmModel(LlmModelEntity entity);

    /**
     * 按编码获取大模型实体。
     *
     * @param modelCode 模型唯一编码
     * @return 模型实体，不存在返回 null
     */
    LlmModelEntity findLlmModelByCode(String modelCode);

    /**
     * 逻辑删除指定编码的大模型。
     *
     * @param modelCode 模型编码
     */
    void deleteLlmModelByCode(String modelCode);

    /**
     * 保存工具插件实体。
     *
     * @param entity 工具实体
     * @return 持久化后的工具实体
     */
    ToolPluginEntity saveToolPlugin(ToolPluginEntity entity);

    /**
     * 按编码查找工具插件实体。
     *
     * @param toolCode 工具编码
     * @return 工具实体，不存在返回 null
     */
    ToolPluginEntity findToolPluginByCode(String toolCode);

    /**
     * 逻辑删除指定编码的工具插件。
     *
     * @param toolCode 工具编码
     */
    void deleteToolPluginByCode(String toolCode);

    /**
     * 保存技能包实体。
     *
     * @param entity 技能包实体
     * @return 持久化后的技能包实体
     */
    SkillPackageEntity saveSkillPackage(SkillPackageEntity entity);

    /**
     * 逻辑删除指定编码的技能包。
     *
     * @param skillCode 技能编码
     */
    void deleteSkillPackageByCode(String skillCode);

    /**
     * 保存知识库文档实体。
     *
     * @param entity 知识文档实体
     * @return 持久化后的文档实体
     */
    KnowledgeDocEntity saveKnowledgeDoc(KnowledgeDocEntity entity);

    /**
     * 逻辑删除指定主键的知识库文档。
     *
     * @param docId 文档主键ID
     */
    void deleteKnowledgeDocById(Long docId);
}
