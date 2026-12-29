package com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.springframework.stereotype.Component;

/**
 * 可视化工作流 CQRS 读操作执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class WorkflowQryExe {

    private final WorkflowQueryTunnel queryTunnel;

    public WorkflowQryExe(WorkflowQueryTunnel queryTunnel) {
        this.queryTunnel = queryTunnel;
    }

    public SingleResponse<WorkflowDTO> getByCode(String workflowCode) {
        WorkflowDTO dto = queryTunnel.getByCode(workflowCode);
        if (dto == null) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "未找到指定编码的工作流: " + workflowCode);
        }
        return SingleResponse.of(dto);
    }

    public MultiResponse<WorkflowDTO> listWorkflows(ResourceListQry qry) {
        return MultiResponse.of(queryTunnel.listWorkflows(qry));
    }
}
