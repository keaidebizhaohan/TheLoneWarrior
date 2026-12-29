package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.rpc;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AdpConstants;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorCodeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ErrorException;
import com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway.AgentEngineRuntimeGateway;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.Disposable;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 基于 Spring WebFlux WebClient 的无状态 Python LangGraph 引擎远程调用适配器。
 * 所有请求均自动透传 X-Session-Id 与 X-User-Id 请求头，配合 Nginx 一致性哈希实现 Sticky Session 路由。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class AgentEngineRuntimeGatewayImpl implements AgentEngineRuntimeGateway {

    private static final Logger logger = LoggerFactory.getLogger(AgentEngineRuntimeGatewayImpl.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public AgentEngineRuntimeGatewayImpl(
            @Value("${lonewarrior.engine.base-url:http://127.0.0.1:8001}") String engineBaseUrl,
            ObjectMapper objectMapper) {
        this.webClient = WebClient.builder()
                .baseUrl(engineBaseUrl)
                .codecs(cfg -> cfg.defaultCodecs().maxInMemorySize(64 * 1024 * 1024))
                .build();
        this.objectMapper = objectMapper;
        logger.info("初始化无状态 Python AI 引擎 RPC 客户端，网关地址: {}", engineBaseUrl);
    }

    @Override
    public Map<String, Object> checkHealth(String sessionId) {
        try {
            return webClient.get()
                    .uri("/api/v1/health")
                    .header(AdpConstants.HEADER_SESSION_ID, StringUtils.defaultString(sessionId))
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.warn("探测底层 Python AI 引擎健康状态失败", e);
            Map<String, Object> fallback = new HashMap<>(4);
            fallback.put("status", "DOWN");
            fallback.put("node_id", "unreachable");
            return fallback;
        }
    }

    @Override
    public AutoCloseable streamAgentChat(String payloadJson, String sessionId, String userId,
                                         Consumer<String> chunkConsumer, Consumer<Throwable> errorConsumer,
                                         Runnable completeCallback) {
        return subscribeSsePost("/api/v1/agent/chat/stream", payloadJson, sessionId, userId,
                chunkConsumer, errorConsumer, completeCallback);
    }

    @Override
    public AutoCloseable streamWorkflowRun(String payloadJson, String sessionId, String userId,
                                           Consumer<String> chunkConsumer, Consumer<Throwable> errorConsumer,
                                           Runnable completeCallback) {
        return subscribeSsePost("/api/v1/workflow/run/stream", payloadJson, sessionId, userId,
                chunkConsumer, errorConsumer, completeCallback);
    }

    @Override
    public AutoCloseable streamApprovalResume(String payloadJson, String sessionId, String userId,
                                              Consumer<String> chunkConsumer, Consumer<Throwable> errorConsumer,
                                              Runnable completeCallback) {
        return subscribeSsePost("/api/v1/runtime/approval", payloadJson, sessionId, userId,
                chunkConsumer, errorConsumer, completeCallback);
    }

    @Override
    public AutoCloseable reconnectStream(String sessionId, String runId, int afterSequence,
                                         Consumer<String> chunkConsumer, Consumer<Throwable> errorConsumer,
                                         Runnable completeCallback) {
        Disposable disposable = webClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/v1/runtime/reconnect")
                        .queryParam("run_id", runId)
                        .queryParam("after_sequence", afterSequence)
                        .build())
                .header(AdpConstants.HEADER_SESSION_ID, StringUtils.defaultString(sessionId))
                .accept(MediaType.TEXT_EVENT_STREAM)
                .retrieve()
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {
                })
                .filter(sse -> sse.data() != null && !sse.data().isBlank())
                .subscribe(
                        sse -> chunkConsumer.accept(sse.data()),
                        throwable -> {
                            logger.error("断线重连 SSE 流异常 (runId={})", runId, throwable);
                            errorConsumer.accept(throwable);
                        },
                        completeCallback
                );
        return disposable::dispose;
    }

    @Override
    public void stopRun(String sessionId, String runId) {
        Map<String, String> body = new HashMap<>(4);
        body.put("session_id", sessionId);
        body.put("run_id", runId);
        webClient.post()
                .uri("/api/v1/runtime/stop")
                .header(AdpConstants.HEADER_SESSION_ID, sessionId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }

    @Override
    public Map<String, Object> uploadSandboxFile(String agentCode, String userId, String sessionId,
                                                 String fileName, byte[] content) {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("agent_code", agentCode);
        builder.part("user_id", userId);
        builder.part("session_id", sessionId);
        builder.part("file", new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        }).contentType(MediaType.APPLICATION_OCTET_STREAM);

        return webClient.post()
                .uri("/api/v1/sandbox/upload")
                .header(AdpConstants.HEADER_SESSION_ID, sessionId)
                .header(AdpConstants.HEADER_USER_ID, userId)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(builder.build()))
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                })
                .block();
    }

    @Override
    public List<Map<String, Object>> listSandboxFiles(String agentCode, String userId, String sessionId) {
        try {
            return webClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/sandbox/files")
                            .queryParam("agent_code", agentCode)
                            .queryParam("user_id", userId)
                            .queryParam("session_id", sessionId)
                            .build())
                    .header(AdpConstants.HEADER_SESSION_ID, sessionId)
                    .header(AdpConstants.HEADER_USER_ID, userId)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.warn("获取沙箱文件列表失败", e);
            return Collections.emptyList();
        }
    }

    @Override
    public byte[] downloadSandboxFile(String agentCode, String userId, String sessionId, String filePath) {
        Map<String, String> req = new HashMap<>(8);
        req.put("agent_code", agentCode);
        req.put("user_id", userId);
        req.put("session_id", sessionId);
        req.put("file_path", filePath);
        try {
            return webClient.post()
                    .uri("/api/v1/sandbox/download")
                    .header(AdpConstants.HEADER_SESSION_ID, sessionId)
                    .header(AdpConstants.HEADER_USER_ID, userId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(req)
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .block();
        } catch (Exception e) {
            logger.error("下载沙箱产物被拦截或失败: {}", filePath, e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "沙箱下载失败或路径越界: " + e.getMessage(), e);
        }
    }

    @Override
    public String debugApiTool(String payloadJson) {
        try {
            String raw = webClient.post()
                    .uri("/api/v1/tools/debug")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payloadJson)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
            Map<String, Object> parsed = objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {
            });
            return String.valueOf(parsed.getOrDefault("result", raw));
        } catch (Exception e) {
            logger.error("调用引擎在线调试工具失败", e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "在线工具调试失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> queryLongTermMemory(String spaceId, String agentCode, String userId, String query) {
        Map<String, Object> req = new HashMap<>(8);
        req.put("space_id", spaceId);
        req.put("agent_code", agentCode);
        req.put("user_id", userId);
        req.put("query", query);
        req.put("top_k", 15);
        try {
            return webClient.post()
                    .uri("/api/v1/memory/query")
                    .header(AdpConstants.HEADER_USER_ID, userId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(req)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.warn("查询外部长期记忆引擎失败", e);
            return Collections.emptyMap();
        }
    }

    @Override
    public void ingestLongTermMemory(String spaceId, String agentCode, String userId, String content) {
        Map<String, Object> req = new HashMap<>(8);
        req.put("space_id", spaceId);
        req.put("agent_code", agentCode);
        req.put("user_id", userId);
        req.put("content", content);
        webClient.post()
                .uri("/api/v1/memory/ingest")
                .header(AdpConstants.HEADER_USER_ID, userId)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(req)
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }

    @Override
    public Map<String, Object> insertLightRagDocument(String payloadJson) {
        try {
            return webClient.post()
                    .uri("/api/v1/lightrag/insert")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payloadJson)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.error("推送文档至 Python LightRAG 框架建图失败", e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "LightRAG 建图失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> queryLightRagKnowledge(String payloadJson) {
        try {
            return webClient.post()
                    .uri("/api/v1/lightrag/query")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payloadJson)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.error("调用 Python LightRAG 框架多模式检索失败", e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "LightRAG 检索失败: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Map<String, Object>> listLightRagWorkspaces(String spaceId) {
        try {
            return webClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/lightrag/workspaces")
                            .queryParam("space_id", StringUtils.defaultIfBlank(spaceId, AdpConstants.DEFAULT_SPACE_ID))
                            .build())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.warn("拉取共享存储上的 LightRAG 工作区列表失败", e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<Map<String, Object>> listSessionMessages(String sessionId, int limit) {
        try {
            return webClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/sessions/{sessionId}/messages")
                            .queryParam("limit", limit)
                            .build(sessionId))
                    .header(AdpConstants.HEADER_SESSION_ID, StringUtils.defaultString(sessionId))
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<List<Map<String, Object>>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.warn("拉取外部会话历史消息失败 (sessionId={})", sessionId, e);
            return Collections.emptyList();
        }
    }

    @Override
    public void deleteSessionHistory(String sessionId) {
        try {
            webClient.delete()
                    .uri("/api/v1/sessions/{sessionId}", sessionId)
                    .header(AdpConstants.HEADER_SESSION_ID, StringUtils.defaultString(sessionId))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
        } catch (Exception e) {
            logger.warn("通知 Python 引擎清理会话历史失败，已保留管理库逻辑删除 (sessionId={})", sessionId, e);
        }
    }

    @Override
    public void syncSkillMarkdown(String skillCode, String skillMarkdown) {
        Map<String, String> body = new HashMap<>(4);
        body.put("skill_code", skillCode);
        body.put("skill_markdown", StringUtils.defaultString(skillMarkdown));
        try {
            webClient.post()
                    .uri("/api/v1/skills/sync-md")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();
        } catch (Exception e) {
            logger.warn("同步 SKILL.md 至共享存储失败，不影响管理库保存 (skillCode={})", skillCode, e);
        }
    }

    @Override
    public Map<String, Object> uploadSkillZip(String skillCode, String fileName, byte[] zipBytes) {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("skill_code", skillCode);
        builder.part("file", new ByteArrayResource(zipBytes) {
            @Override
            public String getFilename() {
                return StringUtils.defaultIfBlank(fileName, skillCode + ".zip");
            }
        }).contentType(MediaType.APPLICATION_OCTET_STREAM);
        try {
            return webClient.post()
                    .uri("/api/v1/skills/upload-zip")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(BodyInserters.fromMultipartData(builder.build()))
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.error("上传并解压 Skill ZIP 至共享存储失败 (skillCode={})", skillCode, e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "Skill ZIP 上传解析失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> pingModel(String payloadJson) {
        try {
            return webClient.post()
                    .uri("/api/v1/models/ping")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(payloadJson)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.error("调用引擎大模型测活接口失败", e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "模型测活调用失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> getLightRagGraph(String spaceId, String kbCode, int maxNodes) {
        try {
            return webClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/lightrag/graph")
                            .queryParam("space_id", spaceId)
                            .queryParam("kb_code", kbCode)
                            .queryParam("max_nodes", maxNodes)
                            .build())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.error("拉取 LightRAG 图谱拓扑失败 (kbCode={})", kbCode, e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "LightRAG 图谱导出失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> previewSandboxFile(String agentCode, String userId, String sessionId, String filePath) {
        try {
            return webClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/sandbox/preview")
                            .queryParam("agent_code", agentCode)
                            .queryParam("user_id", userId)
                            .queryParam("session_id", sessionId)
                            .queryParam("file_path", filePath)
                            .build())
                    .header(AdpConstants.HEADER_SESSION_ID, sessionId)
                    .header(AdpConstants.HEADER_USER_ID, userId)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {
                    })
                    .block();
        } catch (Exception e) {
            logger.warn("沙箱文件预览被拦截或失败: {}", filePath, e);
            throw new ErrorException(ErrorCodeEnum.INTERFACE_ERROR, "沙箱预览失败或路径越界: " + e.getMessage(), e);
        }
    }

    private AutoCloseable subscribeSsePost(String uri,
                                           String payloadJson,
                                           String sessionId,
                                           String userId,
                                           Consumer<String> chunkConsumer,
                                           Consumer<Throwable> errorConsumer,
                                           Runnable completeCallback) {
        Disposable disposable = webClient.post()
                .uri(uri)
                .header(AdpConstants.HEADER_SESSION_ID, StringUtils.defaultString(sessionId))
                .header(AdpConstants.HEADER_USER_ID, StringUtils.defaultString(userId))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(payloadJson)
                .retrieve()
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {
                })
                .filter(sse -> sse.data() != null && !sse.data().isBlank())
                .subscribe(
                        sse -> chunkConsumer.accept(sse.data()),
                        throwable -> {
                            logger.error("订阅 Python 引擎 SSE 流异常 (uri={}, sessionId={})", uri, sessionId, throwable);
                            errorConsumer.accept(throwable);
                        },
                        completeCallback
                );
        return disposable::dispose;
    }
}
