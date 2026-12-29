package com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.assembler;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.WorkflowSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.model.WorkflowEntity;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 工作流领域 App 层 MapStruct 组装器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface WorkflowAssembler {

    /**
     * WorkflowSaveCmd 转 WorkflowEntity。
     *
     * @param cmd 保存命令
     * @return 工作流领域实体
     */
    WorkflowEntity toEntity(WorkflowSaveCmd cmd);

    /**
     * WorkflowEntity 转 WorkflowDTO。
     *
     * @param entity 工作流实体
     * @return 工作流DTO
     */
    WorkflowDTO toDTO(WorkflowEntity entity);
}
