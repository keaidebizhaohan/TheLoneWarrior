package com.nantian.galaxy.lonewarrior.adp.biz.adapter.web;

import com.alibaba.cola.dto.MultiResponse;
import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.AgentAppServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.WorkflowServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.AgentAppSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionCreateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ChatSessionModifyCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.WorkflowSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.PageResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ChatSessionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 智能体应用、可视化 DAG 工作流与对话会话管理 HTTP 控制器。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Tag(name = "智能体与可视化工作流管理")
@RestController
@RequestMapping("/api/adp")
public class AgentAndWorkflowController {

    private final AgentAppServiceI agentAppService;
    private final WorkflowServiceI workflowService;

    public AgentAndWorkflowController(AgentAppServiceI agentAppService, WorkflowServiceI workflowService) {
        this.agentAppService = agentAppService;
        this.workflowService = workflowService;
    }

    @Operation(summary = "分页查询智能体列表")
    @GetMapping("/agents")
    public SingleResponse<PageResultDTO<AgentAppDTO>> pageAgents(
            @RequestParam(required = false) String spaceId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") Integer pageNumber,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        qry.setKeyword(keyword);
        qry.setPageNumber(pageNumber);
        qry.setPageSize(pageSize);
        return agentAppService.pageAgentApps(qry);
    }

    @Operation(summary = "获取单个智能体全量配置")
    @GetMapping("/agents/{agentCode}")
    public SingleResponse<AgentAppDTO> getAgentByCode(@PathVariable String agentCode) {
        return agentAppService.getAgentAppByCode(agentCode);
    }

    @Operation(summary = "保存智能体全量配置")
    @PostMapping("/agents")
    public SingleResponse<AgentAppDTO> saveAgent(@Valid @RequestBody AgentAppSaveCmd cmd) {
        return agentAppService.saveAgentApp(cmd);
    }

    @Operation(summary = "发布上线智能体")
    @PostMapping("/publish/agents/{agentCode}")
    public SingleResponse<AgentAppDTO> publishAgent(@PathVariable String agentCode) {
        return agentAppService.publishAgentApp(agentCode);
    }

    @Operation(summary = "下线智能体")
    @PostMapping("/offline/agents/{agentCode}")
    public SingleResponse<AgentAppDTO> offlineAgent(@PathVariable String agentCode) {
        return agentAppService.offlineAgentApp(agentCode);
    }

    @Operation(summary = "生成或轮换智能体对外OpenAPI密钥")
    @PostMapping("/agents/{agentCode}/api-key")
    public SingleResponse<AgentAppDTO> rotateAgentApiKey(@PathVariable String agentCode) {
        return agentAppService.rotateAgentApiKey(agentCode);
    }

    @Operation(summary = "删除智能体")
    @DeleteMapping("/agents/{agentCode}")
    public Response removeAgent(@PathVariable String agentCode) {
        return agentAppService.removeAgentApp(agentCode);
    }

    @Operation(summary = "获取空间下的可视化工作流列表")
    @GetMapping("/workflows")
    public MultiResponse<WorkflowDTO> listWorkflows(@RequestParam(required = false) String spaceId) {
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        return workflowService.listWorkflows(qry);
    }

    @Operation(summary = "获取单个可视化工作流详情")
    @GetMapping("/workflows/{workflowCode}")
    public SingleResponse<WorkflowDTO> getWorkflow(@PathVariable String workflowCode) {
        return workflowService.getWorkflowByCode(workflowCode);
    }

    @Operation(summary = "保存可视化工作流DAG编排")
    @PostMapping("/workflows")
    public SingleResponse<WorkflowDTO> saveWorkflow(@Valid @RequestBody WorkflowSaveCmd cmd) {
        return workflowService.saveWorkflow(cmd);
    }

    @Operation(summary = "删除可视化工作流")
    @DeleteMapping("/workflows/{workflowCode}")
    public Response removeWorkflow(@PathVariable String workflowCode) {
        return workflowService.removeWorkflow(workflowCode);
    }

    @Operation(summary = "创建对话会话")
    @PostMapping("/sessions")
    public SingleResponse<ChatSessionDTO> createSession(@Valid @RequestBody ChatSessionCreateCmd cmd) {
        return agentAppService.createChatSession(cmd);
    }

    @Operation(summary = "获取智能体会话列表")
    @GetMapping("/sessions")
    public MultiResponse<ChatSessionDTO> listSessions(
            @RequestParam String agentCode,
            @RequestParam(required = false) String userId) {
        ResourceListQry qry = new ResourceListQry();
        qry.setGroupCode(agentCode);
        qry.setUserId(userId);
        return agentAppService.listChatSessions(qry);
    }

    @Operation(summary = "修改会话标题或置顶星标状态")
    @PatchMapping("/sessions/{sessionCode}")
    public SingleResponse<ChatSessionDTO> modifySession(@PathVariable String sessionCode,
                                                        @RequestBody ChatSessionModifyCmd cmd) {
        cmd.setSessionCode(sessionCode);
        return agentAppService.modifyChatSession(cmd);
    }

    @Operation(summary = "删除指定会话并同步清理外部引擎消息历史")
    @DeleteMapping("/sessions/{sessionCode}")
    public Response removeSession(@PathVariable String sessionCode) {
        return agentAppService.removeChatSession(sessionCode);
    }
}
