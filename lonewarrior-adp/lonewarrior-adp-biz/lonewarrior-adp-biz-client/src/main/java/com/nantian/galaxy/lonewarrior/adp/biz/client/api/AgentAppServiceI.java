package com.nantian.galaxy.lonewarrior.adp.biz.client.api;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.AgentAppSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionCreateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionModifyCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;

/**
 * 智能体应用与对话会话管理服务契约。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface AgentAppServiceI {

    /**
     * 保存（新增或更新）智能体全量配置。
     *
     * @param cmd 智能体保存参数
     * @return 智能体详情
     */
    SingleResponse<AgentAppDTO> saveAgentApp(AgentAppSaveCmd cmd);

    /**
     * 发布上线智能体应用。
     *
     * @param agentCode 智能体编码
     * @return 最新状态详情
     */
    SingleResponse<AgentAppDTO> publishAgentApp(String agentCode);

    /**
     * 下线智能体应用。
     *
     * @param agentCode 智能体编码
     * @return 最新状态详情
     */
    SingleResponse<AgentAppDTO> offlineAgentApp(String agentCode);

    /**
     * 按编码查询智能体详情。
     *
     * @param agentCode 智能体编码
     * @return 智能体详情
     */
    SingleResponse<AgentAppDTO> getAgentAppByCode(String agentCode);

    /**
     * 分页查询空间下的智能体列表。
     *
     * @param qry 分页查询参数
     * @return 标准分页结果
     */
    SingleResponse<PageResultDTO<AgentAppDTO>> pageAgentApps(ResourceListQry qry);

    /**
     * 删除指定编码的智能体应用。
     *
     * @param agentCode 智能体编码
     * @return 操作响应
     */
    Response removeAgentApp(String agentCode);

    /**
     * 为智能体新建一个对话会话（分配全局唯一 sessionCode 供网关粘性哈希）。
     *
     * @param cmd 创建会话参数
     * @return 新建会话详情
     */
    SingleResponse<ChatSessionDTO> createChatSession(ChatSessionCreateCmd cmd);

    /**
     * 查询某用户在指定智能体下的会话列表。
     *
     * @param qry 查询条件
     * @return 会话列表
     */
    MultiResponse<ChatSessionDTO> listChatSessions(ResourceListQry qry);

    /**
     * 生成或轮换指定智能体的对外 OpenAPI 访问密钥。
     *
     * @param agentCode 智能体编码
     * @return 包含最新 apiKey 的智能体详情
     */
    SingleResponse<AgentAppDTO> rotateAgentApiKey(String agentCode);

    /**
     * 修改指定对话会话的标题或星标置顶状态。
     *
     * @param cmd 会话修改命令
     * @return 更新后的会话详情
     */
    SingleResponse<ChatSessionDTO> modifyChatSession(ChatSessionModifyCmd cmd);

    /**
     * 逻辑删除指定会话，并通知无状态引擎清理外部会话历史消息与断点快照。
     *
     * @param sessionCode 会话唯一编码
     * @return 操作响应
     */
    Response removeChatSession(String sessionCode);
}
