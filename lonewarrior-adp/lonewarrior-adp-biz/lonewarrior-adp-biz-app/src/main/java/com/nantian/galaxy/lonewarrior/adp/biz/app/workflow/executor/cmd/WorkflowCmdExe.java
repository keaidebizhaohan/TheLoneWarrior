package com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.cmd;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.assembler.WorkflowAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.WorkflowSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.gateway.WorkflowGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.model.WorkflowEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 可视化工作流保存与删除写命令执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class WorkflowCmdExe {

    private final WorkflowAssembler assembler;
    private final WorkflowGateway gateway;

    public WorkflowCmdExe(WorkflowAssembler assembler, WorkflowGateway gateway) {
        this.assembler = assembler;
        this.gateway = gateway;
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<WorkflowDTO> executeSave(WorkflowSaveCmd cmd) {
        WorkflowEntity entity = assembler.toEntity(cmd);
        entity.validateAndNormalize();
        WorkflowEntity saved = gateway.saveWorkflow(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public Response executeRemove(String workflowCode) {
        gateway.deleteByCode(workflowCode);
        return Response.buildSuccess();
    }
}
