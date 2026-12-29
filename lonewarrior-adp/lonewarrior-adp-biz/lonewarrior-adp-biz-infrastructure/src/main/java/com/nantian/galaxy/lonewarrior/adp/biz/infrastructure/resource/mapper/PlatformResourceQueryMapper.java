package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.mapper;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SpaceDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ToolPluginDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.KnowledgeDocDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.LlmModelDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SkillPackageDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SpaceDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.ToolPluginDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * 平台资源中心 CQRS 读链路 DO -> DTO 映射器（MapStruct 编译期生成）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PlatformResourceQueryMapper {

    SpaceDTO toDTO(SpaceDO dataObject);

    List<SpaceDTO> toSpaceDTOList(List<SpaceDO> list);

    LlmModelDTO toDTO(LlmModelDO dataObject);

    List<LlmModelDTO> toLlmDTOList(List<LlmModelDO> list);

    ToolPluginDTO toDTO(ToolPluginDO dataObject);

    List<ToolPluginDTO> toToolDTOList(List<ToolPluginDO> list);

    SkillPackageDTO toDTO(SkillPackageDO dataObject);

    List<SkillPackageDTO> toSkillDTOList(List<SkillPackageDO> list);

    KnowledgeDocDTO toDTO(KnowledgeDocDO dataObject);

    List<KnowledgeDocDTO> toKnowledgeDTOList(List<KnowledgeDocDO> list);
}
