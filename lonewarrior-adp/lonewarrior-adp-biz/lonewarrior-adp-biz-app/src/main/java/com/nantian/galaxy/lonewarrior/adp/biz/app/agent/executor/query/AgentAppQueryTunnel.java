package com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;

import java.util.List;

/**
 * 智能体与会话 CQRS 读操作查询通道接口。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface AgentAppQueryTunnel {

    /**
     * 按编码查询智能体 DTO。
     *
     * @param agentCode 智能体编码
     * @return 智能体DTO，不存在返回 null
     */
    AgentAppDTO getAgentByCode(String agentCode);

    /**
     * 按编码集合批量查询子智能体 DTO。
     *
     * @param agentCodes 智能体编码列表
     * @return 智能体DTO集合
     */
    List<AgentAppDTO> listAgentsByCodes(List<String> agentCodes);

    /**
     * 分页查询智能体 DTO。
     *
     * @param qry 分页与过滤参数
     * @return 标准分页结果
     */
    PageResultDTO<AgentAppDTO> pageAgents(ResourceListQry qry);

    /**
     * 查询某用户在指定智能体下的会话 DTO 列表。
     *
     * @param qry 过滤参数
     * @return 会话DTO列表
     */
    List<ChatSessionDTO> listSessions(ResourceListQry qry);
}
