package com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.springframework.stereotype.Component;

/**
 * 智能体与会话 CQRS 读操作执行器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class AgentAppQryExe {

    private final AgentAppQueryTunnel queryTunnel;

    public AgentAppQryExe(AgentAppQueryTunnel queryTunnel) {
        this.queryTunnel = queryTunnel;
    }

    public SingleResponse<AgentAppDTO> getByCode(String agentCode) {
        AgentAppDTO dto = queryTunnel.getAgentByCode(agentCode);
        if (dto == null) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "未找到智能体应用: " + agentCode);
        }
        return SingleResponse.of(dto);
    }

    public SingleResponse<PageResultDTO<AgentAppDTO>> pageAgents(ResourceListQry qry) {
        return SingleResponse.of(queryTunnel.pageAgents(qry));
    }

    public MultiResponse<ChatSessionDTO> listSessions(ResourceListQry qry) {
        return MultiResponse.of(queryTunnel.listSessions(qry));
    }
}
