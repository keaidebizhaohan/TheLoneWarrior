package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.convertor;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.AgentAppEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.ChatSessionEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.AgentAppDO;
import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.ChatSessionDO;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * 智能体与会话 DO <-> Entity 转换器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AgentAppConvertor {

    AgentAppDO toDO(AgentAppEntity entity);

    AgentAppEntity toEntity(AgentAppDO dataObject);

    ChatSessionDO toDO(ChatSessionEntity entity);

    ChatSessionEntity toEntity(ChatSessionDO dataObject);
}
