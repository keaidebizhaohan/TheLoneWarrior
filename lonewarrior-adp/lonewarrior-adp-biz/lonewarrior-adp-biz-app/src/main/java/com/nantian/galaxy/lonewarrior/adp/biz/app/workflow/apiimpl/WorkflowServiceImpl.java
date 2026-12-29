package com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.apiimpl;

import com.alibaba.cola.catchlog.CatchAndLog;
import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.cmd.WorkflowCmdExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query.WorkflowQryExe;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.WorkflowServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.WorkflowSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.springframework.stereotype.Service;

/**
 * 可视化工作流服务路由器实现。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Service
@CatchAndLog
public class WorkflowServiceImpl implements WorkflowServiceI {

    private final WorkflowCmdExe workflowCmdExe;
    private final WorkflowQryExe workflowQryExe;

    public WorkflowServiceImpl(WorkflowCmdExe workflowCmdExe, WorkflowQryExe workflowQryExe) {
        this.workflowCmdExe = workflowCmdExe;
        this.workflowQryExe = workflowQryExe;
    }

    @Override
    public SingleResponse<WorkflowDTO> saveWorkflow(WorkflowSaveCmd cmd) {
        return workflowCmdExe.executeSave(cmd);
    }

    @Override
    public SingleResponse<WorkflowDTO> getWorkflowByCode(String workflowCode) {
        return workflowQryExe.getByCode(workflowCode);
    }

    @Override
    public MultiResponse<WorkflowDTO> listWorkflows(ResourceListQry qry) {
        return workflowQryExe.listWorkflows(qry);
    }

    @Override
    public Response removeWorkflow(String workflowCode) {
        return workflowCmdExe.executeRemove(workflowCode);
    }
}
