package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nantian.galaxy.lonewarrior.adp.biz.app.agent.executor.query.AgentAppQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.assembler.PlatformResourceAssembler;
import com.nantian.galaxy.lonewarrior.adp.biz.app.resource.executor.query.PlatformResourceQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.app.workflow.executor.query.WorkflowQueryTunnel;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LightRagOperateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.RuntimeExecuteCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentTypeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ToolTypeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.AgentAppDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.LlmModelDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RuntimeInspectionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.ToolPluginDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.WorkflowDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.gateway.PlatformResourceGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.KnowledgeDocEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.resource.model.SkillPackageEntity;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.AgentEngineRuntimeGateway;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.model.RunRecordEntity;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 运行态调度总指挥执行器：将管理平台持久化的模型、工具、技能、知识库与 DAG 工作流配置
 * 组装为自包含的无状态 JSON 契约，调度底层无状态 Python LangGraph 引擎集群。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class RuntimeDispatchExe {

    private static final Logger logger = LoggerFactory.getLogger(RuntimeDispatchExe.class);
    private static final int MAX_KNOWLEDGE_FILE_BYTES = 2 * 1024 * 1024;
    private static final int DEFAULT_GRAPH_NODES = 80;

    private final AgentAppQueryTunnel agentQueryTunnel;
    private final PlatformResourceQueryTunnel resourceQueryTunnel;
    private final PlatformResourceGateway resourceGateway;
    private final PlatformResourceAssembler resourceAssembler;
    private final WorkflowQueryTunnel workflowQueryTunnel;
    private final AgentEngineRuntimeGateway runtimeGateway;
    private final RunAuditRecorder auditRecorder;
    private final ObjectMapper objectMapper;

    public RuntimeDispatchExe(AgentAppQueryTunnel agentQueryTunnel,
                              PlatformResourceQueryTunnel resourceQueryTunnel,
                              PlatformResourceGateway resourceGateway,
                              PlatformResourceAssembler resourceAssembler,
                              WorkflowQueryTunnel workflowQueryTunnel,
                              AgentEngineRuntimeGateway runtimeGateway,
                              RunAuditRecorder auditRecorder,
                              ObjectMapper objectMapper) {
        this.agentQueryTunnel = agentQueryTunnel;
        this.resourceQueryTunnel = resourceQueryTunnel;
        this.resourceGateway = resourceGateway;
        this.resourceAssembler = resourceAssembler;
        this.workflowQueryTunnel = workflowQueryTunnel;
        this.runtimeGateway = runtimeGateway;
        this.auditRecorder = auditRecorder;
        this.objectMapper = objectMapper;
    }

    public SingleResponse<RuntimeInspectionDTO> inspectHealth(String sessionId) {
        Map<String, Object> health = runtimeGateway.checkHealth(sessionId);
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setEngineNodeId(String.valueOf(health.getOrDefault("node_id", "unknown")));
        dto.setEngineStatus(String.valueOf(health.getOrDefault("status", "DOWN")));
        dto.setSandboxMode(String.valueOf(health.getOrDefault("sandbox_mode", "unknown")));
        return SingleResponse.of(dto);
    }

    public AutoCloseable streamAgentOrWorkflowChat(RuntimeExecuteCmd cmd,
                                                   Consumer<String> chunkConsumer,
                                                   Consumer<Throwable> errorConsumer,
                                                   Runnable completeCallback) {
        return streamAgentOrWorkflowChat(cmd, "AGENT", chunkConsumer, errorConsumer, completeCallback);
    }

    /**
     * 按指定审计目标类型（AGENT / OPEN_API）流式启动智能体或其绑定的工作流。
     *
     * @param cmd 运行参数
     * @param targetType 审计目标类型
     * @param chunkConsumer 事件帧消费者
     * @param errorConsumer 异常回调
     * @param completeCallback 完成回调
     * @return 可关闭的上游订阅句柄
     */
    public AutoCloseable streamAgentOrWorkflowChat(RuntimeExecuteCmd cmd,
                                                   String targetType,
                                                   Consumer<String> chunkConsumer,
                                                   Consumer<Throwable> errorConsumer,
                                                   Runnable completeCallback) {
        AgentAppDTO agent = agentQueryTunnel.getAgentByCode(cmd.getAgentCode());
        if (agent == null) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "智能体不存在: " + cmd.getAgentCode());
        }
        String userId = StringUtils.defaultIfBlank(cmd.getUserId(), AdpConstants.DEFAULT_USER_ID);
        if (agent.getAgentType() == AgentTypeEnum.WORKFLOW_AGENT && StringUtils.isNotBlank(agent.getWorkflowCode())) {
            RuntimeExecuteCmd wfCmd = new RuntimeExecuteCmd();
            wfCmd.setSpaceId(agent.getSpaceId());
            wfCmd.setWorkflowCode(agent.getWorkflowCode());
            wfCmd.setSessionId(cmd.getSessionId());
            wfCmd.setUserId(userId);
            Map<String, Object> wfInputs = new HashMap<>(4);
            if (cmd.getInputs() != null) {
                wfInputs.putAll(cmd.getInputs());
            }
            wfInputs.put("query", StringUtils.defaultString(cmd.getQuery()));
            wfInputs.put("input", StringUtils.defaultString(cmd.getQuery()));
            wfCmd.setInputs(wfInputs);
            return streamWorkflowRun(wfCmd, chunkConsumer, errorConsumer, completeCallback);
        }

        String payloadJson = buildStatelessAgentPayload(agent, cmd, userId);
        RunRecordEntity audit = buildAuditTemplate(
                agent.getSpaceId(), targetType, agent.getAgentCode(), cmd.getSessionId(), userId, cmd.getQuery());
        return runtimeGateway.streamAgentChat(payloadJson, cmd.getSessionId(), userId,
                auditRecorder.wrap(audit, chunkConsumer), errorConsumer, completeCallback);
    }

    public AutoCloseable streamWorkflowRun(RuntimeExecuteCmd cmd,
                                           Consumer<String> chunkConsumer,
                                           Consumer<Throwable> errorConsumer,
                                           Runnable completeCallback) {
        WorkflowDTO wf = workflowQueryTunnel.getByCode(cmd.getWorkflowCode());
        if (wf == null) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "工作流不存在: " + cmd.getWorkflowCode());
        }
        String userId = StringUtils.defaultIfBlank(cmd.getUserId(), AdpConstants.DEFAULT_USER_ID);
        String payloadJson = buildStatelessWorkflowPayload(wf, cmd, userId);
        String queryText = cmd.getInputs() == null ? "" : String.valueOf(cmd.getInputs());
        RunRecordEntity audit = buildAuditTemplate(
                wf.getSpaceId(), "WORKFLOW", wf.getWorkflowCode(), cmd.getSessionId(), userId, queryText);
        return runtimeGateway.streamWorkflowRun(payloadJson, cmd.getSessionId(), userId,
                auditRecorder.wrap(audit, chunkConsumer), errorConsumer, completeCallback);
    }

    public AutoCloseable streamApprovalDecision(RuntimeExecuteCmd cmd,
                                                Consumer<String> chunkConsumer,
                                                Consumer<Throwable> errorConsumer,
                                                Runnable completeCallback) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("session_id", cmd.getSessionId());
        root.put("run_id", cmd.getRunId());
        root.put("approved", Boolean.TRUE.equals(cmd.getApproved()));
        root.put("comment", StringUtils.defaultString(cmd.getComment()));
        String userId = StringUtils.defaultIfBlank(cmd.getUserId(), AdpConstants.DEFAULT_USER_ID);
        return runtimeGateway.streamApprovalResume(
                root.toString(), cmd.getSessionId(), userId, chunkConsumer, errorConsumer, completeCallback);
    }

    public AutoCloseable reconnectStream(String sessionId,
                                         String runId,
                                         Integer afterSequence,
                                         Consumer<String> chunkConsumer,
                                         Consumer<Throwable> errorConsumer,
                                         Runnable completeCallback) {
        int seq = afterSequence == null ? -1 : afterSequence;
        return runtimeGateway.reconnectStream(
                sessionId, runId, seq, chunkConsumer, errorConsumer, completeCallback);
    }

    public Response stopRun(RuntimeExecuteCmd cmd) {
        runtimeGateway.stopRun(cmd.getSessionId(), cmd.getRunId());
        return Response.buildSuccess();
    }

    public SingleResponse<RuntimeInspectionDTO> debugTool(RuntimeExecuteCmd cmd) {
        List<ToolPluginDTO> tools = resourceQueryTunnel.listToolPluginsByCodes(
                Collections.singletonList(cmd.getToolCode()));
        if (CollectionUtils.isEmpty(tools)) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "工具不存在: " + cmd.getToolCode());
        }
        ObjectNode root = objectMapper.createObjectNode();
        root.set("tool", buildApiToolNode(tools.get(0)));
        root.set("arguments", objectMapper.valueToTree(
                cmd.getInputs() == null ? Collections.emptyMap() : cmd.getInputs()));
        String result = runtimeGateway.debugApiTool(root.toString());
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setDebugResult(result);
        return SingleResponse.of(dto);
    }

    public SingleResponse<RuntimeInspectionDTO> uploadSandboxFile(String agentCode, String userId, String sessionId,
                                                                  String fileName, byte[] content) {
        Map<String, Object> uploaded = runtimeGateway.uploadSandboxFile(agentCode, userId, sessionId, fileName, content);
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setUploadedFile(uploaded);
        return SingleResponse.of(dto);
    }

    public SingleResponse<RuntimeInspectionDTO> listSessionMessages(String sessionId, Integer limit) {
        int safeLimit = (limit == null || limit <= 0) ? 100 : Math.min(limit, 500);
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setSessionMessages(runtimeGateway.listSessionMessages(sessionId, safeLimit));
        return SingleResponse.of(dto);
    }

    public SingleResponse<SkillPackageDTO> uploadSkillZip(String spaceId,
                                                          String skillCode,
                                                          String name,
                                                          String description,
                                                          String fileName,
                                                          byte[] zipBytes) {
        if (StringUtils.isBlank(skillCode)) {
            throw new ErrorException(ErrorCodeEnum.PARAM_ERROR, "技能编码 skillCode 不能为空");
        }
        Map<String, Object> extracted = runtimeGateway.uploadSkillZip(skillCode, fileName, zipBytes);
        String skillMd = String.valueOf(extracted.getOrDefault("skill_markdown", ""));
        String fileTreeJson = "[]";
        try {
            Object treeObj = extracted.get("file_tree");
            fileTreeJson = objectMapper.writeValueAsString(treeObj == null ? Collections.emptyList() : treeObj);
        } catch (Exception e) {
            logger.warn("序列化 Skill ZIP 文件树失败: {}", skillCode, e);
        }

        SkillPackageEntity entity = new SkillPackageEntity();
        entity.setSpaceId(StringUtils.defaultIfBlank(spaceId, AdpConstants.DEFAULT_SPACE_ID));
        entity.setSkillCode(skillCode.trim());
        entity.setName(StringUtils.defaultIfBlank(name, skillCode.trim()));
        entity.setDescription(StringUtils.defaultString(description));
        entity.setSkillMarkdown(StringUtils.defaultIfBlank(skillMd, "# " + skillCode.trim()));
        entity.setFileTreeJson(fileTreeJson);
        entity.setPublished(Boolean.TRUE);
        entity.validateAndNormalize();
        SkillPackageEntity saved = resourceGateway.saveSkillPackage(entity);
        return SingleResponse.of(resourceAssembler.toDTO(saved));
    }

    public byte[] downloadSandboxFile(String agentCode, String userId, String sessionId, String filePath) {
        return runtimeGateway.downloadSandboxFile(agentCode, userId, sessionId, filePath);
    }

    public SingleResponse<RuntimeInspectionDTO> listSandboxFiles(ResourceListQry qry) {
        String userId = StringUtils.defaultIfBlank(qry.getUserId(), AdpConstants.DEFAULT_USER_ID);
        List<Map<String, Object>> files = runtimeGateway.listSandboxFiles(
                qry.getGroupCode(), userId, qry.getSessionId());
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setSandboxFiles(files);
        return SingleResponse.of(dto);
    }

    @SuppressWarnings("unchecked")
    public SingleResponse<RuntimeInspectionDTO> inspectMemory(ResourceListQry qry) {
        String spaceId = StringUtils.defaultIfBlank(qry.getSpaceId(), AdpConstants.DEFAULT_SPACE_ID);
        String userId = StringUtils.defaultIfBlank(qry.getUserId(), AdpConstants.DEFAULT_USER_ID);
        String searchWord = StringUtils.defaultIfBlank(qry.getKeyword(), "规范 记忆 总结");
        Map<String, Object> raw = runtimeGateway.queryLongTermMemory(
                spaceId, qry.getGroupCode(), userId, searchWord);
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        Object semanticObj = raw.get("semantic_memories");
        if (semanticObj instanceof List) {
            dto.setSemanticMemories((List<Map<String, Object>>) semanticObj);
        } else {
            dto.setSemanticMemories(Collections.emptyList());
        }
        Object graphObj = raw.get("graph_triples");
        if (graphObj instanceof List) {
            dto.setGraphTriples((List<Map<String, Object>>) graphObj);
        } else {
            dto.setGraphTriples(Collections.emptyList());
        }
        return SingleResponse.of(dto);
    }

    public Response ingestMemory(RuntimeExecuteCmd cmd) {
        String spaceId = StringUtils.defaultIfBlank(cmd.getSpaceId(), AdpConstants.DEFAULT_SPACE_ID);
        String userId = StringUtils.defaultIfBlank(cmd.getUserId(), AdpConstants.DEFAULT_USER_ID);
        runtimeGateway.ingestLongTermMemory(spaceId, cmd.getAgentCode(), userId, cmd.getTargetContent());
        return Response.buildSuccess();
    }

    public SingleResponse<RuntimeInspectionDTO> syncLightRag(LightRagOperateCmd cmd) {
        if (StringUtils.isBlank(cmd.getKbCode())) {
            throw new ErrorException(ErrorCodeEnum.PARAM_ERROR, "知识库编码 kbCode 不能为空");
        }
        String spaceId = StringUtils.defaultIfBlank(cmd.getSpaceId(), AdpConstants.DEFAULT_SPACE_ID);
        List<KnowledgeDocDTO> docs = resourceQueryTunnel.listKnowledgeDocsByKbCodes(
                Collections.singletonList(cmd.getKbCode()));
        if (CollectionUtils.isEmpty(docs)) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "该知识库下尚无待建图文档: " + cmd.getKbCode());
        }

        ObjectNode modelNode = buildModelNode(cmd.getModelCode());
        String hitNode = "unknown";
        int indexedCount = 0;
        for (KnowledgeDocDTO doc : docs) {
            ObjectNode req = objectMapper.createObjectNode();
            req.put("space_id", StringUtils.defaultIfBlank(doc.getSpaceId(), spaceId));
            req.put("kb_code", doc.getKbCode());
            if (doc.getId() != null) {
                req.put("doc_id", "kb_doc_" + doc.getId());
            }
            req.put("title", StringUtils.defaultIfBlank(doc.getTitle(), "untitled"));
            req.put("content", StringUtils.defaultString(doc.getContent()));
            req.set("model", modelNode);
            Map<String, Object> res = runtimeGateway.insertLightRagDocument(req.toString());
            hitNode = String.valueOf(res.getOrDefault("node_id", hitNode));
            indexedCount++;
        }

        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setEngineNodeId(hitNode);
        dto.setLightRagAnswer("已将 " + indexedCount + " 篇文档同步构建至 LightRAG 知识图谱 [" + cmd.getKbCode() + "]");
        dto.setLightRagWorkspaces(runtimeGateway.listLightRagWorkspaces(spaceId));
        return SingleResponse.of(dto);
    }

    public SingleResponse<RuntimeInspectionDTO> queryLightRag(LightRagOperateCmd cmd) {
        if (StringUtils.isBlank(cmd.getQuery())) {
            throw new ErrorException(ErrorCodeEnum.PARAM_ERROR, "检索问题 query 不能为空");
        }
        String spaceId = StringUtils.defaultIfBlank(cmd.getSpaceId(), AdpConstants.DEFAULT_SPACE_ID);
        ObjectNode req = objectMapper.createObjectNode();
        req.put("space_id", spaceId);
        req.put("query", cmd.getQuery());
        req.put("mode", StringUtils.defaultIfBlank(cmd.getMode(), "hybrid"));
        req.put("only_need_context", Boolean.TRUE.equals(cmd.getOnlyNeedContext()));
        if (cmd.getTopK() != null) {
            req.put("top_k", cmd.getTopK());
        }
        if (CollectionUtils.isNotEmpty(cmd.getKbCodes())) {
            req.set("kb_codes", objectMapper.valueToTree(cmd.getKbCodes()));
        } else if (StringUtils.isNotBlank(cmd.getKbCode())) {
            req.set("kb_codes", objectMapper.valueToTree(Collections.singletonList(cmd.getKbCode())));
        }
        req.set("model", buildModelNode(cmd.getModelCode()));

        Map<String, Object> raw = runtimeGateway.queryLightRagKnowledge(req.toString());
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setEngineNodeId(String.valueOf(raw.getOrDefault("node_id", "unknown")));
        dto.setLightRagAnswer(String.valueOf(raw.getOrDefault("answer", "")));
        return SingleResponse.of(dto);
    }

    public SingleResponse<RuntimeInspectionDTO> listLightRagWorkspaces(String spaceId) {
        String targetSpace = StringUtils.defaultIfBlank(spaceId, AdpConstants.DEFAULT_SPACE_ID);
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setLightRagWorkspaces(runtimeGateway.listLightRagWorkspaces(targetSpace));
        return SingleResponse.of(dto);
    }

    public SingleResponse<RuntimeInspectionDTO> pingLlmModel(String modelCode) {
        LlmModelDTO model = resourceQueryTunnel.getLlmModelByCode(modelCode);
        if (model == null) {
            throw new ErrorException(ErrorCodeEnum.NO_RESULT, "大模型配置不存在: " + modelCode);
        }
        ObjectNode req = objectMapper.createObjectNode();
        req.set("model", buildModelNode(modelCode));
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setModelPingResult(runtimeGateway.pingModel(req.toString()));
        return SingleResponse.of(dto);
    }

    public SingleResponse<RuntimeInspectionDTO> getLightRagGraph(String spaceId, String kbCode, Integer maxNodes) {
        if (StringUtils.isBlank(kbCode)) {
            throw new ErrorException(ErrorCodeEnum.PARAM_ERROR, "知识库编码 kbCode 不能为空");
        }
        String targetSpace = StringUtils.defaultIfBlank(spaceId, AdpConstants.DEFAULT_SPACE_ID);
        int safeMax = (maxNodes == null || maxNodes < 5) ? DEFAULT_GRAPH_NODES : Math.min(maxNodes, 200);
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setLightRagGraph(runtimeGateway.getLightRagGraph(targetSpace, kbCode.trim(), safeMax));
        return SingleResponse.of(dto);
    }

    public SingleResponse<RuntimeInspectionDTO> previewSandboxFile(String agentCode, String userId,
                                                                   String sessionId, String filePath) {
        String safeUser = StringUtils.defaultIfBlank(userId, AdpConstants.DEFAULT_USER_ID);
        RuntimeInspectionDTO dto = new RuntimeInspectionDTO();
        dto.setSandboxPreview(runtimeGateway.previewSandboxFile(agentCode, safeUser, sessionId, filePath));
        return SingleResponse.of(dto);
    }

    public SingleResponse<KnowledgeDocDTO> uploadKnowledgeFile(String spaceId, String kbCode, String tags,
                                                               Boolean autoIndex, String modelCode,
                                                               String fileName, byte[] fileBytes) {
        if (StringUtils.isBlank(kbCode)) {
            throw new ErrorException(ErrorCodeEnum.PARAM_ERROR, "知识库编码 kbCode 不能为空");
        }
        if (fileBytes == null || fileBytes.length == 0 || fileBytes.length > MAX_KNOWLEDGE_FILE_BYTES) {
            throw new ErrorException(ErrorCodeEnum.PARAM_ERROR, "知识文档不能为空且不得超过 2MB");
        }
        String content = new String(fileBytes, StandardCharsets.UTF_8).replace("\uFEFF", "").trim();
        if (content.isEmpty()) {
            throw new ErrorException(ErrorCodeEnum.PARAM_ERROR, "知识文档解析后正文为空");
        }
        KnowledgeDocEntity entity = new KnowledgeDocEntity();
        entity.setSpaceId(StringUtils.defaultIfBlank(spaceId, AdpConstants.DEFAULT_SPACE_ID));
        entity.setKbCode(kbCode.trim());
        entity.setTitle(resolveDocTitle(fileName, content));
        entity.setContent(content);
        entity.setTags(StringUtils.defaultString(tags));
        entity.normalize();
        KnowledgeDocEntity saved = resourceGateway.saveKnowledgeDoc(entity);
        if (Boolean.TRUE.equals(autoIndex)) {
            indexSingleDoc(saved, modelCode);
        }
        return SingleResponse.of(resourceAssembler.toDTO(saved));
    }

    private void indexSingleDoc(KnowledgeDocEntity doc, String modelCode) {
        ObjectNode req = objectMapper.createObjectNode();
        req.put("space_id", doc.getSpaceId());
        req.put("kb_code", doc.getKbCode());
        req.put("doc_id", "kb_doc_" + doc.getId());
        req.put("title", doc.getTitle());
        req.put("content", doc.getContent());
        req.set("model", buildModelNode(modelCode));
        runtimeGateway.insertLightRagDocument(req.toString());
    }

    private String resolveDocTitle(String fileName, String content) {
        for (String line : content.split("\n", 20)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("#")) {
                String heading = trimmed.replaceFirst("^#+", "").trim();
                if (!heading.isEmpty()) {
                    return StringUtils.abbreviate(heading, 200);
                }
            }
        }
        String baseName = StringUtils.defaultIfBlank(fileName, "上传文档");
        int dotIdx = baseName.lastIndexOf('.');
        return StringUtils.abbreviate(dotIdx > 0 ? baseName.substring(0, dotIdx) : baseName, 200);
    }

    private RunRecordEntity buildAuditTemplate(String spaceId, String targetType, String targetCode,
                                               String sessionId, String userId, String queryText) {
        RunRecordEntity template = new RunRecordEntity();
        template.setSpaceId(StringUtils.defaultIfBlank(spaceId, AdpConstants.DEFAULT_SPACE_ID));
        template.setTargetType(targetType);
        template.setTargetCode(targetCode);
        template.setSessionId(StringUtils.defaultIfBlank(sessionId, "unknown"));
        template.setUserId(userId);
        template.setQueryPreview(StringUtils.abbreviate(StringUtils.defaultString(queryText), 480));
        return template;
    }

    private String buildStatelessAgentPayload(AgentAppDTO agent, RuntimeExecuteCmd cmd, String userId) {
        ObjectNode root = objectMapper.createObjectNode();
        if (StringUtils.isNotBlank(cmd.getRunId())) {
            root.put("run_id", cmd.getRunId());
        }
        root.put("space_id", StringUtils.defaultIfBlank(agent.getSpaceId(), AdpConstants.DEFAULT_SPACE_ID));
        root.put("agent_code", agent.getAgentCode());
        root.put("session_id", cmd.getSessionId());
        root.put("user_id", userId);
        root.put("query", StringUtils.defaultString(cmd.getQuery()));
        root.put("system_prompt", StringUtils.defaultString(agent.getSystemPrompt()));
        root.put("enable_sandbox", Boolean.TRUE.equals(agent.getSandboxEnabled()));
        root.put("require_sandbox_approval", Boolean.TRUE.equals(agent.getSandboxApprovalRequired()));
        root.put("enable_long_term_memory", Boolean.TRUE.equals(agent.getLongTermMemoryEnabled()));
        root.set("model", buildModelNode(agent.getModelCode()));

        if (CollectionUtils.isNotEmpty(cmd.getUploadedFiles())) {
            root.set("uploaded_files", objectMapper.valueToTree(cmd.getUploadedFiles()));
        }
        appendToolsAndMcp(root, parseStringList(agent.getToolCodesJson()));
        appendSkills(root, parseStringList(agent.getSkillCodesJson()));
        appendKnowledge(root, parseStringList(agent.getKbCodesJson()));
        appendSubAgents(root, parseStringList(agent.getSubAgentCodesJson()));
        return root.toString();
    }

    private String buildStatelessWorkflowPayload(WorkflowDTO wf, RuntimeExecuteCmd cmd, String userId) {
        try {
            ObjectNode wfDef = (ObjectNode) objectMapper.readTree(wf.getDagDslJson());
            wfDef.put("workflow_code", wf.getWorkflowCode());
            wfDef.put("name", wf.getName());

            ObjectNode root = objectMapper.createObjectNode();
            if (StringUtils.isNotBlank(cmd.getRunId())) {
                root.put("run_id", cmd.getRunId());
            }
            root.put("space_id", StringUtils.defaultIfBlank(wf.getSpaceId(), AdpConstants.DEFAULT_SPACE_ID));
            root.put("session_id", cmd.getSessionId());
            root.put("user_id", userId);
            root.set("workflow", wfDef);
            root.set("inputs", objectMapper.valueToTree(
                    cmd.getInputs() == null ? Collections.emptyMap() : cmd.getInputs()));
            root.set("default_model", buildModelNode(wf.getDefaultModelCode()));
            return root.toString();
        } catch (Exception e) {
            logger.error("序列化工作流 DAG JSON 失败", e);
            throw new ErrorException(ErrorCodeEnum.DATA_ERROR, "工作流 DAG JSON 格式非法", e);
        }
    }

    private ObjectNode buildModelNode(String modelCode) {
        ObjectNode node = objectMapper.createObjectNode();
        LlmModelDTO model = StringUtils.isBlank(modelCode) ? null : resourceQueryTunnel.getLlmModelByCode(modelCode);
        if (model == null) {
            node.put("provider", "MOCK");
            node.put("model_name", "mock-chat");
            node.put("base_url", "mock://local");
            node.put("api_key", "");
            return node;
        }
        node.put("provider", model.getProvider());
        node.put("model_name", model.getModelName());
        node.put("base_url", model.getBaseUrl());
        node.put("api_key", StringUtils.defaultString(model.getApiKey()));
        if (model.getMaxTokens() != null) {
            node.put("max_tokens", model.getMaxTokens());
        }
        return node;
    }

    private void appendToolsAndMcp(ObjectNode root, List<String> toolCodes) {
        if (CollectionUtils.isEmpty(toolCodes)) {
            return;
        }
        ArrayNode apiTools = root.putArray("api_tools");
        ArrayNode mcpServers = root.putArray("mcp_servers");
        for (ToolPluginDTO tool : resourceQueryTunnel.listToolPluginsByCodes(toolCodes)) {
            if (tool.getToolType() == ToolTypeEnum.MCP) {
                ObjectNode mcpNode = mcpServers.addObject();
                mcpNode.put("server_code", tool.getToolCode());
                mcpNode.put("endpoint_url", tool.getEndpointUrl());
                mcpNode.put("require_approval", Boolean.TRUE.equals(tool.getRequireApproval()));
            } else {
                apiTools.add(buildApiToolNode(tool));
            }
        }
    }

    private ObjectNode buildApiToolNode(ToolPluginDTO tool) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("name", tool.getName());
        node.put("display_name", StringUtils.defaultString(tool.getDisplayName()));
        node.put("description", tool.getDescription());
        node.put("api_url", tool.getEndpointUrl());
        node.put("request_type", StringUtils.defaultIfBlank(tool.getRequestMethod(), "POST"));
        node.put("require_approval", Boolean.TRUE.equals(tool.getRequireApproval()));
        try {
            if (StringUtils.isNotBlank(tool.getInputSchemaJson())) {
                node.set("input_params_schema", objectMapper.readTree(tool.getInputSchemaJson()));
            }
            if (StringUtils.isNotBlank(tool.getParamMappingsJson())) {
                node.set("api_params", objectMapper.readTree(tool.getParamMappingsJson()));
            }
            if (StringUtils.isNotBlank(tool.getAuthConfigJson())) {
                node.set("auth_config", objectMapper.readTree(tool.getAuthConfigJson()));
            }
        } catch (Exception e) {
            logger.warn("解析工具 {} 的扩展 JSON 配置异常，采用默认空映射", tool.getToolCode(), e);
        }
        return node;
    }

    private void appendSkills(ObjectNode root, List<String> skillCodes) {
        if (CollectionUtils.isEmpty(skillCodes)) {
            return;
        }
        ArrayNode skills = root.putArray("skills");
        for (SkillPackageDTO sk : resourceQueryTunnel.listSkillPackagesByCodes(skillCodes)) {
            ObjectNode skNode = skills.addObject();
            skNode.put("skill_code", sk.getSkillCode());
            skNode.put("name", sk.getName());
            skNode.put("description", StringUtils.defaultString(sk.getDescription()));
            skNode.put("skill_markdown", StringUtils.defaultString(sk.getSkillMarkdown()));
        }
    }

    private void appendKnowledge(ObjectNode root, List<String> kbCodes) {
        if (CollectionUtils.isEmpty(kbCodes)) {
            return;
        }
        root.set("kb_codes", objectMapper.valueToTree(kbCodes));
        ArrayNode snippets = root.putArray("knowledge_snippets");
        for (KnowledgeDocDTO doc : resourceQueryTunnel.listKnowledgeDocsByKbCodes(kbCodes)) {
            ObjectNode item = snippets.addObject();
            item.put("source", doc.getKbCode() + "/" + doc.getTitle());
            item.put("content", doc.getContent());
        }
    }

    private void appendSubAgents(ObjectNode root, List<String> subCodes) {
        if (CollectionUtils.isEmpty(subCodes)) {
            return;
        }
        ArrayNode subs = root.putArray("sub_agents");
        for (AgentAppDTO sub : agentQueryTunnel.listAgentsByCodes(subCodes)) {
            ObjectNode item = subs.addObject();
            item.put("agent_code", sub.getAgentCode());
            item.put("name", sub.getName());
            item.put("description", StringUtils.defaultIfBlank(sub.getDescription(), sub.getName()));
            item.put("system_prompt", StringUtils.defaultString(sub.getSystemPrompt()));
            item.set("model", buildModelNode(sub.getModelCode()));
        }
    }

    private List<String> parseStringList(String rawJson) {
        if (StringUtils.isBlank(rawJson)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(rawJson, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            logger.warn("解析 JSON 字符串列表失败: {}", rawJson, e);
            return Collections.emptyList();
        }
    }
}
