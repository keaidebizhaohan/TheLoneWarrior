package com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.cmd;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.assembler.AgentAppAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.AgentAppSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionCreateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionModifyCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.gateway.AgentAppGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.AgentAppEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.ChatSessionEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.AgentEngineRuntimeGateway;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 智能体应用与对话会话写命令执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class AgentAppCmdExe {

    private final AgentAppAssembler assembler;
    private final AgentAppGateway gateway;
    private final AgentEngineRuntimeGateway runtimeGateway;

    public AgentAppCmdExe(AgentAppAssembler assembler,
                          AgentAppGateway gateway,
                          AgentEngineRuntimeGateway runtimeGateway) {
        this.assembler = assembler;
        this.gateway = gateway;
        this.runtimeGateway = runtimeGateway;
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<AgentAppDTO> executeSave(AgentAppSaveCmd cmd) {
        AgentAppEntity entity = assembler.toEntity(cmd);
        // 保存命令不携带 OpenAPI 密钥，沿用库中已签发的密钥，避免每次编辑配置都导致密钥失效
        AgentAppEntity existing = gateway.findAgentByCode(cmd.getAgentCode());
        if (existing != null) {
            entity.setApiKey(existing.getApiKey());
        }
        entity.validateAndNormalize();
        AgentAppEntity saved = gateway.saveAgent(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<AgentAppDTO> executePublish(String agentCode) {
        AgentAppEntity entity = requireAgent(agentCode);
        entity.publish();
        AgentAppEntity saved = gateway.saveAgent(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<AgentAppDTO> executeOffline(String agentCode) {
        AgentAppEntity entity = requireAgent(agentCode);
        entity.offline();
        AgentAppEntity saved = gateway.saveAgent(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<AgentAppDTO> executeRotateApiKey(String agentCode) {
        AgentAppEntity entity = requireAgent(agentCode);
        entity.rotateApiKey();
        AgentAppEntity saved = gateway.saveAgent(entity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public Response executeRemove(String agentCode) {
        gateway.deleteAgentByCode(agentCode);
        return Response.buildSuccess();
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<ChatSessionDTO> executeCreateSession(ChatSessionCreateCmd cmd) {
        ChatSessionEntity sessionEntity = assembler.toEntity(cmd);
        sessionEntity.initializeNewSession();
        ChatSessionEntity saved = gateway.saveChatSession(sessionEntity);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public SingleResponse<ChatSessionDTO> executeModifySession(ChatSessionModifyCmd cmd) {
        ChatSessionEntity existing = gateway.findChatSessionByCode(cmd.getSessionCode());
        if (existing == null) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "会话不存在: " + cmd.getSessionCode());
        }
        existing.applyModification(cmd.getTitle(), cmd.getPinned());
        ChatSessionEntity saved = gateway.saveChatSession(existing);
        return SingleResponse.of(assembler.toDTO(saved));
    }

    @Transactional(rollbackFor = Exception.class)
    public Response executeRemoveSession(String sessionCode) {
        gateway.deleteChatSessionByCode(sessionCode);
        runtimeGateway.deleteSessionHistory(sessionCode);
        return Response.buildSuccess();
    }

    private AgentAppEntity requireAgent(String agentCode) {
        AgentAppEntity entity = gateway.findAgentByCode(agentCode);
        if (entity == null) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "智能体不存在: " + agentCode);
        }
        return entity;
    }
}
