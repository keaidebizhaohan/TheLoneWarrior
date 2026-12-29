package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.assembler;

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
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.KnowledgeDocEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.LlmModelEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SkillPackageEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SpaceEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.ToolPluginEntity;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 平台资源中心 App 层 MapStruct 组装器（负责 Cmd -> Entity 与 Entity -> DTO 编译期转换）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PlatformResourceAssembler {

    /**
     * SpaceSaveCmd 转 SpaceEntity。
     *
     * @param cmd 空间保存命令
     * @return 空间领域实体
     */
    SpaceEntity toEntity(SpaceSaveCmd cmd);

    /**
     * SpaceEntity 转 SpaceDTO。
     *
     * @param entity 空间领域实体
     * @return 空间DTO
     */
    SpaceDTO toDTO(SpaceEntity entity);

    /**
     * LlmModelSaveCmd 转 LlmModelEntity。
     *
     * @param cmd 模型保存命令
     * @return 模型领域实体
     */
    LlmModelEntity toEntity(LlmModelSaveCmd cmd);

    /**
     * LlmModelEntity 转 LlmModelDTO。
     *
     * @param entity 模型领域实体
     * @return 模型DTO
     */
    LlmModelDTO toDTO(LlmModelEntity entity);

    /**
     * ToolPluginSaveCmd 转 ToolPluginEntity。
     *
     * @param cmd 工具保存命令
     * @return 工具领域实体
     */
    ToolPluginEntity toEntity(ToolPluginSaveCmd cmd);

    /**
     * ToolPluginEntity 转 ToolPluginDTO。
     *
     * @param entity 工具领域实体
     * @return 工具DTO
     */
    ToolPluginDTO toDTO(ToolPluginEntity entity);

    /**
     * SkillPackageSaveCmd 转 SkillPackageEntity。
     *
     * @param cmd 技能包保存命令
     * @return 技能包领域实体
     */
    SkillPackageEntity toEntity(SkillPackageSaveCmd cmd);

    /**
     * SkillPackageEntity 转 SkillPackageDTO。
     *
     * @param entity 技能包领域实体
     * @return 技能包DTO
     */
    SkillPackageDTO toDTO(SkillPackageEntity entity);

    /**
     * KnowledgeDocSaveCmd 转 KnowledgeDocEntity。
     *
     * @param cmd 知识文档保存命令
     * @return 知识文档领域实体
     */
    KnowledgeDocEntity toEntity(KnowledgeDocSaveCmd cmd);

    /**
     * KnowledgeDocEntity 转 KnowledgeDocDTO。
     *
     * @param entity 知识文档领域实体
     * @return 知识文档DTO
     */
    KnowledgeDocDTO toDTO(KnowledgeDocEntity entity);
}
