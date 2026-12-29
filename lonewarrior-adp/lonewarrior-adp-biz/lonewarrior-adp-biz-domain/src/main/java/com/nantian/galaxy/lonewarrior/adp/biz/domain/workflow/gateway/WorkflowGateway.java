package com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.gateway;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.model.WorkflowEntity;

/**
 * 工作流领域防腐层网关接口。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface WorkflowGateway {

    /**
     * 保存工作流领域实体。
     *
     * @param entity 工作流实体
     * @return 持久化后的工作流实体
     */
    WorkflowEntity saveWorkflow(WorkflowEntity entity);

    /**
     * 按编码获取工作流领域实体。
     *
     * @param workflowCode 工作流唯一编码
     * @return 工作流实体，不存在返回 null
     */
    WorkflowEntity findByCode(String workflowCode);

    /**
     * 逻辑删除指定编码的工作流。
     *
     * @param workflowCode 工作流编码
     */
    void deleteByCode(String workflowCode);
}
