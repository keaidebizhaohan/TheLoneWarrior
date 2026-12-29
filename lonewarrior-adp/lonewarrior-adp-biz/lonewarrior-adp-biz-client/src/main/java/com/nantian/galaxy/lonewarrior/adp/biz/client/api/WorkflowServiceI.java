package com.nantian.galaxy.lonewarrior.adp.biz.client.api;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.WorkflowSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;

/**
 * 可视化 DAG 工作流编排管理服务契约。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface WorkflowServiceI {

    /**
     * 保存（新增或更新）可视化 DAG 工作流编排定义。
     *
     * @param cmd 工作流保存命令
     * @return 保存后的工作流DTO
     */
    SingleResponse<WorkflowDTO> saveWorkflow(WorkflowSaveCmd cmd);

    /**
     * 根据编码查询单个工作流完整编排定义。
     *
     * @param workflowCode 工作流唯一编码
     * @return 工作流DTO
     */
    SingleResponse<WorkflowDTO> getWorkflowByCode(String workflowCode);

    /**
     * 查询空间下的工作流列表。
     *
     * @param qry 查询条件
     * @return 工作流列表
     */
    MultiResponse<WorkflowDTO> listWorkflows(ResourceListQry qry);

    /**
     * 删除指定编码的工作流。
     *
     * @param workflowCode 工作流编码
     * @return 操作响应
     */
    Response removeWorkflow(String workflowCode);
}
