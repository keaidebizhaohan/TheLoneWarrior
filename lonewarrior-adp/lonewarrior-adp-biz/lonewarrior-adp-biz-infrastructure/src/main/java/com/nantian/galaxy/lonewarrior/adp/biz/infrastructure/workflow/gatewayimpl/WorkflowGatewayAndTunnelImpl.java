package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.gatewayimpl;

import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query.WorkflowQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.gateway.WorkflowGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.model.WorkflowEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.convertor.WorkflowConvertor;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.dataobject.WorkflowDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.mapper.WorkflowQueryMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.repository.WorkflowRepository;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 工作流领域网关与 CQRS 查询通道实现。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Repository
public class WorkflowGatewayAndTunnelImpl implements WorkflowGateway, WorkflowQueryTunnel {

    private final WorkflowRepository repository;
    private final WorkflowConvertor convertor;
    private final WorkflowQueryMapper queryMapper;

    public WorkflowGatewayAndTunnelImpl(WorkflowRepository repository,
                                        WorkflowConvertor convertor,
                                        WorkflowQueryMapper queryMapper) {
        this.repository = repository;
        this.convertor = convertor;
        this.queryMapper = queryMapper;
    }

    @Override
    public WorkflowEntity saveWorkflow(WorkflowEntity entity) {
        WorkflowDO existing = repository.findByWorkflowCodeIs(entity.getWorkflowCode());
        WorkflowDO toSave = convertor.toDO(entity);
        if (existing != null) {
            toSave.setId(existing.getId());
            toSave.setCreatedAt(existing.getCreatedAt());
        }
        toSave.setDeleted(AdpConstants.NOT_DELETED);
        return convertor.toEntity(repository.save(toSave));
    }

    @Override
    public WorkflowEntity findByCode(String workflowCode) {
        WorkflowDO found = repository.findByWorkflowCodeIsAndDeletedIs(workflowCode, AdpConstants.NOT_DELETED);
        return found == null ? null : convertor.toEntity(found);
    }

    @Override
    public void deleteByCode(String workflowCode) {
        WorkflowDO found = repository.findByWorkflowCodeIsAndDeletedIs(workflowCode, AdpConstants.NOT_DELETED);
        if (found != null) {
            found.setDeleted(AdpConstants.DELETED);
            repository.save(found);
        }
    }

    @Override
    public WorkflowDTO getByCode(String workflowCode) {
        WorkflowDO found = repository.findByWorkflowCodeIsAndDeletedIs(workflowCode, AdpConstants.NOT_DELETED);
        return found == null ? null : queryMapper.toDTO(found);
    }

    @Override
    public List<WorkflowDTO> listWorkflows(ResourceListQry qry) {
        String spaceId = (qry == null || StringUtils.isBlank(qry.getSpaceId()))
                ? AdpConstants.DEFAULT_SPACE_ID : qry.getSpaceId().trim();
        return queryMapper.toDTOList(
                repository.findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(spaceId, AdpConstants.NOT_DELETED));
    }
}
