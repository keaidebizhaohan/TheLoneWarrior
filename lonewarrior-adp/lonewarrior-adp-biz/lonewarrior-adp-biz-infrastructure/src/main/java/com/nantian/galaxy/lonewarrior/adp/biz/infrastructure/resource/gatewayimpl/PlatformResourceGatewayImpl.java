package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.gatewayimpl;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway.PlatformResourceGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.KnowledgeDocEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.LlmModelEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SkillPackageEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SpaceEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.ToolPluginEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.convertor.PlatformResourceConvertor;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.KnowledgeDocDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.LlmModelDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SkillPackageDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SpaceDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.ToolPluginDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.KnowledgeDocRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.LlmModelRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.SkillPackageRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.SpaceRepository;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository.ToolPluginRepository;
import org.springframework.stereotype.Repository;

/**
 * 平台资源中心领域网关 JPA 实现。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Repository
public class PlatformResourceGatewayImpl implements PlatformResourceGateway {

    private final SpaceRepository spaceRepository;
    private final LlmModelRepository llmModelRepository;
    private final ToolPluginRepository toolPluginRepository;
    private final SkillPackageRepository skillPackageRepository;
    private final KnowledgeDocRepository knowledgeDocRepository;
    private final PlatformResourceConvertor convertor;

    public PlatformResourceGatewayImpl(SpaceRepository spaceRepository,
                                       LlmModelRepository llmModelRepository,
                                       ToolPluginRepository toolPluginRepository,
                                       SkillPackageRepository skillPackageRepository,
                                       KnowledgeDocRepository knowledgeDocRepository,
                                       PlatformResourceConvertor convertor) {
        this.spaceRepository = spaceRepository;
        this.llmModelRepository = llmModelRepository;
        this.toolPluginRepository = toolPluginRepository;
        this.skillPackageRepository = skillPackageRepository;
        this.knowledgeDocRepository = knowledgeDocRepository;
        this.convertor = convertor;
    }

    @Override
    public SpaceEntity saveSpace(SpaceEntity entity) {
        SpaceDO existing = spaceRepository.findBySpaceCodeIsAndDeletedIs(entity.getSpaceCode(), AdpConstants.NOT_DELETED);
        SpaceDO toSave = convertor.toDO(entity);
        if (existing != null) {
            toSave.setId(existing.getId());
            toSave.setCreatedAt(existing.getCreatedAt());
        }
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(spaceRepository.save(toSave));
    }

    @Override
    public LlmModelEntity saveLlmModel(LlmModelEntity entity) {
        LlmModelDO existing = llmModelRepository.findByModelCodeIs(entity.getModelCode());
        LlmModelDO toSave = convertor.toDO(entity);
        if (existing != null) {
            toSave.setId(existing.getId());
            toSave.setCreatedAt(existing.getCreatedAt());
        }
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(llmModelRepository.save(toSave));
    }

    @Override
    public LlmModelEntity findLlmModelByCode(String modelCode) {
        LlmModelDO found = llmModelRepository.findByModelCodeIsAndDeletedIs(modelCode, AdpConstants.NOT_DELETED);
        return found == null ? null : convertor.toEntity(found);
    }

    @Override
    public void deleteLlmModelByCode(String modelCode) {
        LlmModelDO found = llmModelRepository.findByModelCodeIsAndDeletedIs(modelCode, AdpConstants.NOT_DELETED);
        if (found != null) {
            found.setDeleted(AdpConstants.DELETED);
            llmModelRepository.save(found);
        }
    }

    @Override
    public ToolPluginEntity saveToolPlugin(ToolPluginEntity entity) {
        ToolPluginDO existing = toolPluginRepository.findByToolCodeIs(entity.getToolCode());
        ToolPluginDO toSave = convertor.toDO(entity);
        if (existing != null) {
            toSave.setId(existing.getId());
            toSave.setCreatedAt(existing.getCreatedAt());
        }
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(toolPluginRepository.save(toSave));
    }

    @Override
    public ToolPluginEntity findToolPluginByCode(String toolCode) {
        ToolPluginDO found = toolPluginRepository.findByToolCodeIsAndDeletedIs(toolCode, AdpConstants.NOT_DELETED);
        return found == null ? null : convertor.toEntity(found);
    }

    @Override
    public void deleteToolPluginByCode(String toolCode) {
        ToolPluginDO found = toolPluginRepository.findByToolCodeIsAndDeletedIs(toolCode, AdpConstants.NOT_DELETED);
        if (found != null) {
            found.setDeleted(AdpConstants.DELETED);
            toolPluginRepository.save(found);
        }
    }

    @Override
    public SkillPackageEntity saveSkillPackage(SkillPackageEntity entity) {
        SkillPackageDO existing = skillPackageRepository.findBySkillCodeIs(entity.getSkillCode());
        SkillPackageDO toSave = convertor.toDO(entity);
        if (existing != null) {
            toSave.setId(existing.getId());
            toSave.setCreatedAt(existing.getCreatedAt());
        }
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(skillPackageRepository.save(toSave));
    }

    @Override
    public void deleteSkillPackageByCode(String skillCode) {
        SkillPackageDO found = skillPackageRepository.findBySkillCodeIsAndDeletedIs(skillCode, AdpConstants.NOT_DELETED);
        if (found != null) {
            found.setDeleted(AdpConstants.DELETED);
            skillPackageRepository.save(found);
        }
    }

    @Override
    public KnowledgeDocEntity saveKnowledgeDoc(KnowledgeDocEntity entity) {
        KnowledgeDocDO toSave = convertor.toDO(entity);
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(knowledgeDocRepository.save(toSave));
    }

    @Override
    public void deleteKnowledgeDocById(Long docId) {
        KnowledgeDocDO found = knowledgeDocRepository.findByIdIsAndDeletedIs(docId, AdpConstants.NOT_DELETED);
        if (found != null) {
            found.setDeleted(AdpConstants.DELETED);
            knowledgeDocRepository.save(found);
        }
    }
}
