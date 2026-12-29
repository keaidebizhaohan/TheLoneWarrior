package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject.AgentAppDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * 智能体应用 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface AgentAppRepository extends JpaRepository<AgentAppDO, Long> {

    /**
     * 按智能体编码查询单条记录（包含已逻辑删除记录，用于同编码重建复用主键）。
     *
     * @param agentCode 智能体编码
     * @return 智能体DO，不存在返回 null
     */
    AgentAppDO findByAgentCodeIs(String agentCode);

    /**
     * 按智能体编码与删除标记查询单个智能体。
     *
     * @param agentCode 智能体编码
     * @param deleted 删除标记
     * @return 智能体DO，不存在返回 null
     */
    AgentAppDO findByAgentCodeIsAndDeletedIs(String agentCode, Integer deleted);

    /**
     * 查询空间下的全部智能体。
     *
     * @param spaceId 空间编码
     * @param deleted 删除标记
     * @return 智能体DO列表
     */
    List<AgentAppDO> findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(String spaceId, Integer deleted);

    /**
     * 按编码集合查询智能体。
     *
     * @param agentCodes 智能体编码集合
     * @param deleted 删除标记
     * @return 智能体DO列表
     */
    List<AgentAppDO> findAllByAgentCodeInAndDeletedIs(Collection<String> agentCodes, Integer deleted);
}
