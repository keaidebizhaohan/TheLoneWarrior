package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.gatewayimpl;

import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query.PlatformResourceQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SpaceDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ToolPluginDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.LlmModelDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.mapper.PlatformResourceQueryMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.KnowledgeDocRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.LlmModelRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.SkillPackageRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.SpaceRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.ToolPluginRepository;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * 平台资源中心 CQRS 读通道实现（Infrastructure 层内部闭环查询 DO 并通过 MapStruct 转化为 DTO）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class PlatformResourceQueryTunnelImpl implements PlatformResourceQueryTunnel {

    private final SpaceRepository spaceRepository;
    private final LlmModelRepository llmModelRepository;
    private final ToolPluginRepository toolPluginRepository;
    private final SkillPackageRepository skillPackageRepository;
    private final KnowledgeDocRepository knowledgeDocRepository;
    private final PlatformResourceQueryMapper queryMapper;

    public PlatformResourceQueryTunnelImpl(SpaceRepository spaceRepository,
                                           LlmModelRepository llmModelRepository,
                                           ToolPluginRepository toolPluginRepository,
                                           SkillPackageRepository skillPackageRepository,
                                           KnowledgeDocRepository knowledgeDocRepository,
                                           PlatformResourceQueryMapper queryMapper) {
        this.spaceRepository = spaceRepository;
        this.llmModelRepository = llmModelRepository;
        this.toolPluginRepository = toolPluginRepository;
        this.skillPackageRepository = skillPackageRepository;
        this.knowledgeDocRepository = knowledgeDocRepository;
        this.queryMapper = queryMapper;
    }

    @Override
    public List<SpaceDTO> listSpaces(ResourceListQry qry) {
        return queryMapper.toSpaceDTOList(spaceRepository.findAllByDeletedIsOrderByIdAsc(AdpConstants.NOT_DELETED));
    }

    @Override
    public List<LlmModelDTO> listLlmModels(ResourceListQry qry) {
        String spaceId = resolveSpace(qry);
        return queryMapper.toLlmDTOList(
                llmModelRepository.findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(spaceId, AdpConstants.NOT_DELETED));
    }

    @Override
    public LlmModelDTO getLlmModelByCode(String modelCode) {
        LlmModelDO found = llmModelRepository.findByModelCodeIsAndDeletedIs(modelCode, AdpConstants.NOT_DELETED);
        return found == null ? null : queryMapper.toDTO(found);
    }

    @Override
    public List<ToolPluginDTO> listToolPlugins(ResourceListQry qry) {
        String spaceId = resolveSpace(qry);
        return queryMapper.toToolDTOList(
                toolPluginRepository.findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(spaceId, AdpConstants.NOT_DELETED));
    }

    @Override
    public List<ToolPluginDTO> listToolPluginsByCodes(List<String> toolCodes) {
        if (CollectionUtils.isEmpty(toolCodes)) {
            return Collections.emptyList();
        }
        return queryMapper.toToolDTOList(
                toolPluginRepository.findAllByToolCodeInAndDeletedIs(toolCodes, AdpConstants.NOT_DELETED));
    }

    @Override
    public List<SkillPackageDTO> listSkillPackages(ResourceListQry qry) {
        String spaceId = resolveSpace(qry);
        return queryMapper.toSkillDTOList(
                skillPackageRepository.findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(spaceId, AdpConstants.NOT_DELETED));
    }

    @Override
    public List<SkillPackageDTO> listSkillPackagesByCodes(List<String> skillCodes) {
        if (CollectionUtils.isEmpty(skillCodes)) {
            return Collections.emptyList();
        }
        return queryMapper.toSkillDTOList(
                skillPackageRepository.findAllBySkillCodeInAndDeletedIs(skillCodes, AdpConstants.NOT_DELETED));
    }

    @Override
    public List<KnowledgeDocDTO> listKnowledgeDocs(ResourceListQry qry) {
        String spaceId = resolveSpace(qry);
        return queryMapper.toKnowledgeDTOList(
                knowledgeDocRepository.findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(spaceId, AdpConstants.NOT_DELETED));
    }

    @Override
    public List<KnowledgeDocDTO> listKnowledgeDocsByKbCodes(List<String> kbCodes) {
        if (CollectionUtils.isEmpty(kbCodes)) {
            return Collections.emptyList();
        }
        return queryMapper.toKnowledgeDTOList(
                knowledgeDocRepository.findAllByKbCodeInAndDeletedIs(kbCodes, AdpConstants.NOT_DELETED));
    }

    private String resolveSpace(ResourceListQry qry) {
        if (qry == null || StringUtils.isBlank(qry.getSpaceId())) {
            return AdpConstants.DEFAULT_SPACE_ID;
        }
        return qry.getSpaceId().trim();
    }
}
