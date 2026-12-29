package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd;

import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.assembler.PlatformResourceAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.SpaceSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SpaceDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway.PlatformResourceGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SpaceEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 保存工作空间命令执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class SpaceSaveCmdExe {

    private final PlatformResourceAssembler assembler;
    private final PlatformResourceGateway gateway;

    public SpaceSaveCmdExe(PlatformResourceAssembler assembler, PlatformResourceGateway gateway) {
        this.assembler = assembler;
        this.gateway = gateway;
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<SpaceDTO> execute(SpaceSaveCmd cmd) {
        SpaceEntity entity = assembler.toEntity(cmd);
        entity.validateAndNormalize();
        SpaceEntity saved = gateway.saveSpace(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }
}
