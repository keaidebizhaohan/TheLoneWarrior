package com.nantian.galaxy.lonewarrior.adp.biz.app.agent.apiimpl;

import com.alibaba.cola.catchlog.CatchAndLog;
import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.cmd.AgentAppCmdExe;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query.AgentAppQryExe;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.AgentAppServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.AgentAppSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionCreateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionModifyCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.springframework.stereotype.Service;

/**
 * 智能体应用与对话会话服务路由器实现。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Service
@CatchAndLog
public class AgentAppServiceImpl implements AgentAppServiceI {

    private final AgentAppCmdExe cmdExe;
    private final AgentAppQryExe qryExe;

    public AgentAppServiceImpl(AgentAppCmdExe cmdExe, AgentAppQryExe qryExe) {
        this.cmdExe = cmdExe;
        this.qryExe = qryExe;
    }

    @Override
    public SingleResponse<AgentAppDTO> saveAgentApp(AgentAppSaveCmd cmd) {
        return cmdExe.executeSave(cmd);
    }

    @Override
    public SingleResponse<AgentAppDTO> publishAgentApp(String agentCode) {
        return cmdExe.executePublish(agentCode);
    }

    @Override
    public SingleResponse<AgentAppDTO> offlineAgentApp(String agentCode) {
        return cmdExe.executeOffline(agentCode);
    }

    @Override
    public SingleResponse<AgentAppDTO> rotateAgentApiKey(String agentCode) {
        return cmdExe.executeRotateApiKey(agentCode);
    }

    @Override
    public SingleResponse<AgentAppDTO> getAgentAppByCode(String agentCode) {
        return qryExe.getByCode(agentCode);
    }

    @Override
    public SingleResponse<PageResultDTO<AgentAppDTO>> pageAgentApps(ResourceListQry qry) {
        return qryExe.pageAgents(qry);
    }

    @Override
    public Response removeAgentApp(String agentCode) {
        return cmdExe.executeRemove(agentCode);
    }

    @Override
    public SingleResponse<ChatSessionDTO> createChatSession(ChatSessionCreateCmd cmd) {
        return cmdExe.executeCreateSession(cmd);
    }

    @Override
    public MultiResponse<ChatSessionDTO> listChatSessions(ResourceListQry qry) {
        return qryExe.listSessions(qry);
    }

    @Override
    public SingleResponse<ChatSessionDTO> modifyChatSession(ChatSessionModifyCmd cmd) {
        return cmdExe.executeModifySession(cmd);
    }

    @Override
    public Response removeChatSession(String sessionCode) {
        return cmdExe.executeRemoveSession(sessionCode);
    }
}
