package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.ChatSessionDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 对话会话 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface ChatSessionRepository extends JpaRepository<ChatSessionDO, Long> {

    /**
     * 按智能体编码、用户ID与删除状态查询会话列表。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param deleted 删除标记
     * @return 会话DO列表
     */
    List<ChatSessionDO> findAllByAgentCodeIsAndUserIdIsAndDeletedIsOrderByUpdatedAtDesc(String agentCode,
                                                                                        String userId,
                                                                                        Integer deleted);

    /**
     * 按会话唯一编码与删除标记查询单条会话记录。
     *
     * @param sessionCode 会话编码
     * @param deleted 删除标记
     * @return 会话DO，不存在返回 null
     */
    ChatSessionDO findBySessionCodeIsAndDeletedIs(String sessionCode, Integer deleted);
}
