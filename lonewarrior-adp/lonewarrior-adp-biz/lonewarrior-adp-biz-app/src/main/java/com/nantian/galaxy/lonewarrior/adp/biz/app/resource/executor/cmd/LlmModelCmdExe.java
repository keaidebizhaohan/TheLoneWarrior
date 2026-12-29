package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.assembler.PlatformResourceAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LlmModelSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway.PlatformResourceGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.LlmModelEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 大模型配置保存与删除命令执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class LlmModelCmdExe {

    private final PlatformResourceAssembler assembler;
    private final PlatformResourceGateway gateway;

    public LlmModelCmdExe(PlatformResourceAssembler assembler, PlatformResourceGateway gateway) {
        this.assembler = assembler;
        this.gateway = gateway;
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<LlmModelDTO> executeSave(LlmModelSaveCmd cmd) {
        LlmModelEntity entity = assembler.toEntity(cmd);
        entity.validateAndNormalize();
        LlmModelEntity saved = gateway.saveLlmModel(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public Response executeRemove(String modelCode) {
        gateway.deleteLlmModelByCode(modelCode);
        return Response.buildSuccess();
    }
}
