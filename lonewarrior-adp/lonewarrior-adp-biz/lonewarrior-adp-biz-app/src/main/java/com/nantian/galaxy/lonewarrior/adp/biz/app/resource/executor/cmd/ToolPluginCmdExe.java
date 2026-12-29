package com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.cmd;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.assembler.PlatformResourceAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ToolPluginSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ToolPluginDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway.PlatformResourceGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.ToolPluginEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 工具与 MCP 插件保存及删除命令执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class ToolPluginCmdExe {

    private final PlatformResourceAssembler assembler;
    private final PlatformResourceGateway gateway;

    public ToolPluginCmdExe(PlatformResourceAssembler assembler, PlatformResourceGateway gateway) {
        this.assembler = assembler;
        this.gateway = gateway;
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<ToolPluginDTO> executeSave(ToolPluginSaveCmd cmd) {
        ToolPluginEntity entity = assembler.toEntity(cmd);
        entity.validateAndNormalize();
        ToolPluginEntity saved = gateway.saveToolPlugin(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public Response executeRemove(String toolCode) {
        gateway.deleteToolPluginByCode(toolCode);
        return Response.buildSuccess();
    }
}
