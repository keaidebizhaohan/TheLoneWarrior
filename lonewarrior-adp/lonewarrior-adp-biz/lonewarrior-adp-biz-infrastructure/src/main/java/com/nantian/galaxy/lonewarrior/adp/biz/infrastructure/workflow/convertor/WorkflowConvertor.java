package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.convertor;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.model.WorkflowEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.dataobject.WorkflowDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 工作流 DO <-> Entity 转换器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface WorkflowConvertor {

    WorkflowDO toDO(WorkflowEntity entity);

    WorkflowEntity toEntity(WorkflowDO dataObject);
}
