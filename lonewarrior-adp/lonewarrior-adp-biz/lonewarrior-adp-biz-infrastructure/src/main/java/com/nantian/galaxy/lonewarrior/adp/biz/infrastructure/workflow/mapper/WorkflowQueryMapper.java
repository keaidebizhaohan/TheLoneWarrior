package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.mapper;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.dataobject.WorkflowDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * 工作流 CQRS DO -> DTO 查询映射器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface WorkflowQueryMapper {

    WorkflowDTO toDTO(WorkflowDO dataObject);

    List<WorkflowDTO> toDTOList(List<WorkflowDO> list);
}
