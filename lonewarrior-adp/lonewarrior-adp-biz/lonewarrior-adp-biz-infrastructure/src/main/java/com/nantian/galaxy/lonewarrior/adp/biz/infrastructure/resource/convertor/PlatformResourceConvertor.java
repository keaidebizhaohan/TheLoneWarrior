package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.convertor;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.KnowledgeDocEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.LlmModelEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SkillPackageEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SpaceEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.ToolPluginEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.KnowledgeDocDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.LlmModelDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SkillPackageDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SpaceDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.ToolPluginDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 平台资源中心 DO 与领域 Entity 互相转换器（MapStruct 编译期生成）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PlatformResourceConvertor {

    SpaceDO toDO(SpaceEntity entity);

    SpaceEntity toEntity(SpaceDO dataObject);

    LlmModelDO toDO(LlmModelEntity entity);

    LlmModelEntity toEntity(LlmModelDO dataObject);

    ToolPluginDO toDO(ToolPluginEntity entity);

    ToolPluginEntity toEntity(ToolPluginDO dataObject);

    SkillPackageDO toDO(SkillPackageEntity entity);

    SkillPackageEntity toEntity(SkillPackageDO dataObject);

    KnowledgeDocDO toDO(KnowledgeDocEntity entity);

    KnowledgeDocEntity toEntity(KnowledgeDocDO dataObject);
}
