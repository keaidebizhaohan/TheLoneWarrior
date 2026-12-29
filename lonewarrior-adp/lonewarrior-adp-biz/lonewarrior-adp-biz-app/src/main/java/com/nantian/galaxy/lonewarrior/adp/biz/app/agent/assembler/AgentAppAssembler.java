package com.nantian.galaxy.lonewarrior.adp.biz.app.agent.assembler;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.AgentAppSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionCreateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.AgentAppEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.ChatSessionEntity;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 智能体应用与会话 App 层 MapStruct 组装器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AgentAppAssembler {

    /**
     * AgentAppSaveCmd 转 AgentAppEntity。
     *
     * @param cmd 智能体保存命令
     * @return 智能体领域实体
     */
    AgentAppEntity toEntity(AgentAppSaveCmd cmd);

    /**
     * AgentAppEntity 转 AgentAppDTO。
     *
     * @param entity 智能体领域实体
     * @return 智能体DTO
     */
    AgentAppDTO toDTO(AgentAppEntity entity);

    /**
     * ChatSessionCreateCmd 转 ChatSessionEntity。
     *
     * @param cmd 创建会话命令
     * @return 会话领域实体
     */
    ChatSessionEntity toEntity(ChatSessionCreateCmd cmd);

    /**
     * ChatSessionEntity 转 ChatSessionDTO。
     *
     * @param entity 会话领域实体
     * @return 会话DTO
     */
    ChatSessionDTO toDTO(ChatSessionEntity entity);
}
