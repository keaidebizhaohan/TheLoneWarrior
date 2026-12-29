package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.mapper;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.AgentAppDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.ChatSessionDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * 智能体与会话 CQRS DO -> DTO 映射器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AgentAppQueryMapper {

    AgentAppDTO toDTO(AgentAppDO dataObject);

    List<AgentAppDTO> toAgentDTOList(List<AgentAppDO> list);

    ChatSessionDTO toDTO(ChatSessionDO dataObject);

    List<ChatSessionDTO> toSessionDTOList(List<ChatSessionDO> list);
}
