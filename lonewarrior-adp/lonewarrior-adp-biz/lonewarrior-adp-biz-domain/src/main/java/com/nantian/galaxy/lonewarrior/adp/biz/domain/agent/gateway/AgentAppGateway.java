package com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.gateway;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.AgentAppEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.agent.model.ChatSessionEntity;

/**
 * 智能体与会话领域防腐层网关接口。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface AgentAppGateway {

    /**
     * 保存智能体应用实体。
     *
     * @param entity 智能体实体
     * @return 持久化后的实体
     */
    AgentAppEntity saveAgent(AgentAppEntity entity);

    /**
     * 按编码查询智能体实体。
     *
     * @param agentCode 智能体唯一编码
     * @return 智能体实体，不存在返回 null
     */
    AgentAppEntity findAgentByCode(String agentCode);

    /**
     * 逻辑删除指定编码的智能体。
     *
     * @param agentCode 智能体编码
     */
    void deleteAgentByCode(String agentCode);

    /**
     * 保存对话会话实体。
     *
     * @param sessionEntity 会话实体
     * @return 持久化后的会话实体
     */
    ChatSessionEntity saveChatSession(ChatSessionEntity sessionEntity);

    /**
     * 按会话唯一编码查询会话实体。
     *
     * @param sessionCode 会话唯一编码
     * @return 会话实体，不存在返回 null
     */
    ChatSessionEntity findChatSessionByCode(String sessionCode);

    /**
     * 逻辑删除指定编码的对话会话。
     *
     * @param sessionCode 会话唯一编码
     */
    void deleteChatSessionByCode(String sessionCode);
}
