package com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;

import java.util.List;

/**
 * 工作流 CQRS 读操作查询通道接口。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface WorkflowQueryTunnel {

    /**
     * 按编码查询工作流 DTO。
     *
     * @param workflowCode 工作流编码
     * @return 工作流DTO，不存在返回 null
     */
    WorkflowDTO getByCode(String workflowCode);

    /**
     * 查询空间下的工作流 DTO 列表。
     *
     * @param qry 查询条件
     * @return 工作流DTO集合
     */
    List<WorkflowDTO> listWorkflows(ResourceListQry qry);
}
