package com.nantian.galaxy.lonewarrior.adp.biz.adapter.web;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.AgentRuntimeServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LightRagOperateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.RuntimeExecuteCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.DashboardOverviewDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RuntimeInspectionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 智能体与工作流运行态调度控制器（严格遵循 COLA 分层，仅依赖 Client 层 AgentRuntimeServiceI 契约）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Tag(name = "运行时流式网关与沙箱记忆能力")
@RestController
@RequestMapping("/api/adp/runtimes")
public class AgentRuntimeController {

    private static final Logger logger = LoggerFactory.getLogger(AgentRuntimeController.class);
    private static final long SSE_TIMEOUT_MS = 3600_000L;

    private final AgentRuntimeServiceI runtimeService;

    public AgentRuntimeController(AgentRuntimeServiceI runtimeService) {
        this.runtimeService = runtimeService;
    }

    @Operation(summary = "探测底层无状态Python引擎集群健康与Sticky命中节点")
    @GetMapping("/health")
    public SingleResponse<RuntimeInspectionDTO> checkEngineHealth(
            @RequestParam(required = false) String sessionId) {
        return runtimeService.inspectEngineHealth(sessionId);
    }

    @Operation(summary = "聚合查询工作台总览大盘指标、集群节点分布与最近运行轨迹")
    @GetMapping("/dashboard")
    public SingleResponse<DashboardOverviewDTO> getDashboardOverview(
            @RequestParam(required = false) String spaceId) {
        return runtimeService.getDashboardOverview(spaceId);
    }

    @Operation(summary = "探测大模型配置的连通性与端到端响应延迟")
    @PostMapping("/models/{modelCode}/ping")
    public SingleResponse<RuntimeInspectionDTO> pingModel(@PathVariable String modelCode) {
        return runtimeService.pingLlmModel(modelCode);
    }

    @Operation(summary = "Agent流式对话SSE接口")
    @PostMapping(value = "/agent-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAgentChat(@Valid @RequestBody RuntimeExecuteCmd cmd) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<AutoCloseable> subscriptionRef = new AtomicReference<>();
        bindLifecycleCleanup(emitter, subscriptionRef);
        AutoCloseable handle = runtimeService.streamAgentChat(
                cmd,
                data -> sendSseChunk(emitter, subscriptionRef, data),
                emitter::completeWithError,
                emitter::complete
        );
        subscriptionRef.set(handle);
        return emitter;
    }

    @Operation(summary = "可视化DAG工作流流式试运行SSE接口")
    @PostMapping(value = "/workflow-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamWorkflowRun(@Valid @RequestBody RuntimeExecuteCmd cmd) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<AutoCloseable> subscriptionRef = new AtomicReference<>();
        bindLifecycleCleanup(emitter, subscriptionRef);
        AutoCloseable handle = runtimeService.streamWorkflowRun(
                cmd,
                data -> sendSseChunk(emitter, subscriptionRef, data),
                emitter::completeWithError,
                emitter::complete
        );
        subscriptionRef.set(handle);
        return emitter;
    }

    @Operation(summary = "高危操作人工审批决策并跨节点流式恢复SSE接口")
    @PostMapping(value = "/approval-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamApproval(@Valid @RequestBody RuntimeExecuteCmd cmd) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<AutoCloseable> subscriptionRef = new AtomicReference<>();
        bindLifecycleCleanup(emitter, subscriptionRef);
        AutoCloseable handle = runtimeService.streamApprovalDecision(
                cmd,
                data -> sendSseChunk(emitter, subscriptionRef, data),
                emitter::completeWithError,
                emitter::complete
        );
        subscriptionRef.set(handle);
        return emitter;
    }

    @Operation(summary = "SSE断线重连并从Redis总线续传事件帧")
    @GetMapping(value = "/reconnect", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter reconnectStream(@RequestParam String sessionId,
                                      @RequestParam String runId,
                                      @RequestParam(defaultValue = "-1") Integer afterSequence) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<AutoCloseable> subscriptionRef = new AtomicReference<>();
        bindLifecycleCleanup(emitter, subscriptionRef);
        AutoCloseable handle = runtimeService.reconnectStream(
                sessionId,
                runId,
                afterSequence,
                data -> sendSseChunk(emitter, subscriptionRef, data),
                emitter::completeWithError,
                emitter::complete
        );
        subscriptionRef.set(handle);
        return emitter;
    }

    @Operation(summary = "跨节点停止正在运行的任务")
    @PostMapping("/stop")
    public Response stopRunningTask(@Valid @RequestBody RuntimeExecuteCmd cmd) {
        return runtimeService.stopRun(cmd);
    }

    @Operation(summary = "查询外部数据库持久化的会话历史消息")
    @GetMapping("/sessions/{sessionId}/messages")
    public SingleResponse<RuntimeInspectionDTO> listSessionMessages(
            @PathVariable String sessionId,
            @RequestParam(defaultValue = "100") Integer limit) {
        return runtimeService.listSessionMessages(sessionId, limit);
    }

    @Operation(summary = "上传文件至会话专属隔离沙箱")
    @PostMapping(value = "/sandbox/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SingleResponse<Map<String, Object>> uploadSandboxFile(
            @RequestParam("agentCode") String agentCode,
            @RequestParam("sessionId") String sessionId,
            @RequestParam(value = "userId", defaultValue = AdpConstants.DEFAULT_USER_ID) String userId,
            @RequestParam("file") MultipartFile file) {
        try {
            SingleResponse<RuntimeInspectionDTO> resp = runtimeService.uploadSandboxFile(
                    agentCode, userId, sessionId, file.getOriginalFilename(), file.getBytes());
            Map<String, Object> uploaded = resp.getData() == null ? null : resp.getData().getUploadedFile();
            return SingleResponse.of(uploaded);
        } catch (IOException e) {
            logger.error("读取上传附件字节流失败", e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "上传沙箱文件失败", e);
        }
    }

    @Operation(summary = "查询会话沙箱文件列表")
    @GetMapping("/sandbox/files")
    public SingleResponse<RuntimeInspectionDTO> listSandboxFiles(
            @RequestParam String agentCode,
            @RequestParam String sessionId,
            @RequestParam(required = false) String userId) {
        ResourceListQry qry = new ResourceListQry();
        qry.setGroupCode(agentCode);
        qry.setSessionId(sessionId);
        qry.setUserId(userId);
        return runtimeService.listSandboxFiles(qry);
    }

    @Operation(summary = "在沙箱安全门禁保护下读取文件在线预览内容")
    @GetMapping("/sandbox/preview")
    public SingleResponse<RuntimeInspectionDTO> previewSandboxFile(
            @RequestParam String agentCode,
            @RequestParam String sessionId,
            @RequestParam String filePath,
            @RequestParam(required = false) String userId) {
        return runtimeService.previewSandboxFile(agentCode, userId, sessionId, filePath);
    }

    @Operation(summary = "安全下载沙箱生成的文件产物")
    @PostMapping("/sandbox/download")
    public ResponseEntity<byte[]> downloadSandboxFile(@Valid @RequestBody RuntimeExecuteCmd cmd) {
        String userId = StringUtils.defaultIfBlank(cmd.getUserId(), AdpConstants.DEFAULT_USER_ID);
        byte[] content = runtimeService.downloadSandboxFile(
                cmd.getAgentCode(), userId, cmd.getSessionId(), cmd.getTargetContent());
        String rawPath = StringUtils.defaultIfBlank(cmd.getTargetContent(), "artifact.bin");
        int slashIdx = rawPath.lastIndexOf('/');
        String fileName = slashIdx >= 0 ? rawPath.substring(slashIdx + 1) : rawPath;
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .body(content);
    }

    @Operation(summary = "上传Skill ZIP压缩包至共享存储并自动解析注册技能元数据")
    @PostMapping(value = "/skills/upload-zip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SingleResponse<SkillPackageDTO> uploadSkillZip(
            @RequestParam(value = "spaceId", defaultValue = AdpConstants.DEFAULT_SPACE_ID) String spaceId,
            @RequestParam("skillCode") String skillCode,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam("file") MultipartFile file) {
        try {
            return runtimeService.uploadSkillZip(
                    spaceId, skillCode, name, description, file.getOriginalFilename(), file.getBytes());
        } catch (IOException e) {
            logger.error("读取上传 Skill ZIP 字节流失败", e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "读取 Skill ZIP 失败", e);
        }
    }

    @Operation(summary = "在线单步调试API工具插件")
    @PostMapping("/tools/debug")
    public SingleResponse<RuntimeInspectionDTO> debugTool(@RequestBody RuntimeExecuteCmd cmd) {
        return runtimeService.debugTool(cmd);
    }

    @Operation(summary = "检索外部长期语义记忆与Neo4j知识图谱")
    @GetMapping("/memories")
    public SingleResponse<RuntimeInspectionDTO> inspectMemories(
            @RequestParam(required = false) String spaceId,
            @RequestParam String agentCode,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String keyword) {
        ResourceListQry qry = new ResourceListQry();
        qry.setSpaceId(spaceId);
        qry.setGroupCode(agentCode);
        qry.setUserId(userId);
        qry.setKeyword(keyword);
        return runtimeService.inspectLongTermMemory(qry);
    }

    @Operation(summary = "手动注入外部长期记忆")
    @PostMapping("/memories")
    public Response ingestMemory(@RequestBody RuntimeExecuteCmd cmd) {
        return runtimeService.ingestLongTermMemory(cmd);
    }

    @Operation(summary = "同步构建LightRAG知识图谱与向量索引")
    @PostMapping("/lightrag/index")
    public SingleResponse<RuntimeInspectionDTO> syncLightRagIndex(@RequestBody LightRagOperateCmd cmd) {
        return runtimeService.syncKnowledgeToLightRag(cmd);
    }

    @Operation(summary = "调用LightRAG执行五种模式(naive/local/global/hybrid/mix)知识检索")
    @PostMapping("/lightrag/query")
    public SingleResponse<RuntimeInspectionDTO> queryLightRag(@RequestBody LightRagOperateCmd cmd) {
        return runtimeService.queryLightRag(cmd);
    }

    @Operation(summary = "查询共享存储上已构建完成的LightRAG知识库工作区")
    @GetMapping("/lightrag/workspaces")
    public SingleResponse<RuntimeInspectionDTO> listLightRagWorkspaces(
            @RequestParam(required = false) String spaceId) {
        return runtimeService.listLightRagWorkspaces(spaceId);
    }

    @Operation(summary = "获取指定LightRAG知识库工作区的实体关系图谱拓扑快照")
    @GetMapping("/lightrag/graph")
    public SingleResponse<RuntimeInspectionDTO> getLightRagGraph(
            @RequestParam(required = false) String spaceId,
            @RequestParam String kbCode,
            @RequestParam(defaultValue = "80") Integer maxNodes) {
        return runtimeService.getLightRagGraph(spaceId, kbCode, maxNodes);
    }

    @Operation(summary = "上传本地文本类文档入库并支持可选自动构建LightRAG知识图谱")
    @PostMapping(value = "/knowledge-docs/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SingleResponse<KnowledgeDocDTO> uploadKnowledgeFile(
            @RequestParam(value = "spaceId", defaultValue = AdpConstants.DEFAULT_SPACE_ID) String spaceId,
            @RequestParam("kbCode") String kbCode,
            @RequestParam(value = "tags", required = false) String tags,
            @RequestParam(value = "autoIndex", defaultValue = "false") Boolean autoIndex,
            @RequestParam(value = "modelCode", required = false) String modelCode,
            @RequestParam("file") MultipartFile file) {
        try {
            return runtimeService.uploadKnowledgeFile(
                    spaceId, kbCode, tags, autoIndex, modelCode, file.getOriginalFilename(), file.getBytes());
        } catch (IOException e) {
            logger.error("读取上传知识文档字节流失败", e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "读取上传知识文档失败", e);
        }
    }

    private void bindLifecycleCleanup(SseEmitter emitter, AtomicReference<AutoCloseable> subscriptionRef) {
        Runnable cancelAction = () -> closeQuietly(subscriptionRef.getAndSet(null));
        emitter.onCompletion(cancelAction);
        emitter.onTimeout(() -> {
            logger.warn("SSE 连接超时，正在取消上游 Python 引擎订阅");
            cancelAction.run();
        });
        emitter.onError(err -> cancelAction.run());
    }

    private void sendSseChunk(SseEmitter emitter,
                              AtomicReference<AutoCloseable> subscriptionRef,
                              String jsonChunk) {
        try {
            emitter.send(SseEmitter.event().data(jsonChunk));
        } catch (IOException e) {
            logger.warn("客户端已关闭SSE连接，停止转发并取消上游订阅");
            closeQuietly(subscriptionRef.getAndSet(null));
            emitter.complete();
        }
    }

    private void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception e) {
            logger.warn("关闭上游 SSE 订阅句柄失败", e);
        }
    }
}
