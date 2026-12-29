package com.nantian.galaxy.lonewarrior.adp.biz.domain.runtime.gateway;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 面向底层无状态 Python LangGraph 引擎集群（经 Nginx 粘性网关负载均衡）的领域防腐接口。
 * 纯 JDK 契约，不暴露任何 WebClient / Reactor / Spring 框架类型。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface AgentEngineRuntimeGateway {

    /**
     * 探测引擎健康状态并返回命中的无状态节点信息。
     *
     * @param sessionId 粘性路由会话ID
     * @return 节点状态字典
     */
    Map<String, Object> checkHealth(String sessionId);

    /**
     * 流式调用 Python 引擎的 LangGraph Agent 对话接口，逐帧回调 SSE data JSON。
     *
     * @param payloadJson 自包含的Agent运行请求JSON
     * @param sessionId 粘性路由会话ID
     * @param userId 用户ID
     * @param chunkConsumer SSE事件帧消费者
     * @param errorConsumer 异常回调消费者
     * @param completeCallback 完成回调
     * @return 可关闭的订阅句柄
     */
    AutoCloseable streamAgentChat(String payloadJson,
                                  String sessionId,
                                  String userId,
                                  Consumer<String> chunkConsumer,
                                  Consumer<Throwable> errorConsumer,
                                  Runnable completeCallback);

    /**
     * 流式调用 Python 引擎的动态 DAG 工作流接口，逐帧回调节点事件。
     *
     * @param payloadJson 自包含的Workflow运行请求JSON
     * @param sessionId 粘性路由会话ID
     * @param userId 用户ID
     * @param chunkConsumer SSE事件帧消费者
     * @param errorConsumer 异常回调消费者
     * @param completeCallback 完成回调
     * @return 可关闭的订阅句柄
     */
    AutoCloseable streamWorkflowRun(String payloadJson,
                                    String sessionId,
                                    String userId,
                                    Consumer<String> chunkConsumer,
                                    Consumer<Throwable> errorConsumer,
                                    Runnable completeCallback);

    /**
     * 流式调用跨节点人工审批恢复接口。
     *
     * @param payloadJson 审批决定JSON
     * @param sessionId 粘性路由会话ID
     * @param userId 用户ID
     * @param chunkConsumer SSE事件帧消费者
     * @param errorConsumer 异常回调消费者
     * @param completeCallback 完成回调
     * @return 可关闭的订阅句柄
     */
    AutoCloseable streamApprovalResume(String payloadJson,
                                       String sessionId,
                                       String userId,
                                       Consumer<String> chunkConsumer,
                                       Consumer<Throwable> errorConsumer,
                                       Runnable completeCallback);

    /**
     * 断线重连订阅 Python 引擎在外部 Redis 中缓冲的 SSE 事件帧。
     *
     * @param sessionId 粘性路由会话ID
     * @param runId 运行实例ID
     * @param afterSequence 上次已收到的最大序号
     * @param chunkConsumer SSE事件帧消费者
     * @param errorConsumer 异常回调消费者
     * @param completeCallback 完成回调
     * @return 可关闭的订阅句柄
     */
    AutoCloseable reconnectStream(String sessionId,
                                  String runId,
                                  int afterSequence,
                                  Consumer<String> chunkConsumer,
                                  Consumer<Throwable> errorConsumer,
                                  Runnable completeCallback);

    /**
     * 发送跨节点停止信号中断指定运行。
     *
     * @param sessionId 会话ID
     * @param runId 运行ID
     */
    void stopRun(String sessionId, String runId);

    /**
     * 上传文件到指定用户与会话的隔离沙箱工作区。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @param fileName 原始文件名
     * @param content 文件字节内容
     * @return 沙箱文件元数据字典
     */
    Map<String, Object> uploadSandboxFile(String agentCode,
                                          String userId,
                                          String sessionId,
                                          String fileName,
                                          byte[] content);

    /**
     * 查询当前会话沙箱内的文件列表。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @return 文件信息集合
     */
    List<Map<String, Object>> listSandboxFiles(String agentCode, String userId, String sessionId);

    /**
     * 在安全门禁保护下从沙箱下载文件字节流。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @param filePath 沙箱文件路径
     * @return 文件字节数组
     */
    byte[] downloadSandboxFile(String agentCode, String userId, String sessionId, String filePath);

    /**
     * 在线单步调试 API 工具插件。
     *
     * @param payloadJson 工具定义与入参JSON
     * @return 调试输出文本
     */
    String debugApiTool(String payloadJson);

    /**
     * 双路查询外部长期记忆（数据库语义记忆 + Neo4j 知识图谱）。
     *
     * @param spaceId 空间编码
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param query 检索词
     * @return 包含 semantic_memories 与 graph_triples 的结果字典
     */
    Map<String, Object> queryLongTermMemory(String spaceId, String agentCode, String userId, String query);

    /**
     * 手动注入一条外部长期记忆。
     *
     * @param spaceId 空间编码
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param content 记忆正文
     */
    void ingestLongTermMemory(String spaceId, String agentCode, String userId, String content);

    /**
     * 向底层无状态 Python LightRAG 框架推送单篇文档进行切片与知识图谱构建。
     *
     * @param payloadJson LightRAG 入库请求 JSON
     * @return 索引结果字典
     */
    Map<String, Object> insertLightRagDocument(String payloadJson);

    /**
     * 调用底层无状态 Python LightRAG 框架执行多模式知识检索。
     *
     * @param payloadJson LightRAG 检索请求 JSON
     * @return 检索结果字典
     */
    Map<String, Object> queryLightRagKnowledge(String payloadJson);

    /**
     * 查询指定空间在共享存储卷上已初始化的 LightRAG 工作区清单。
     *
     * @param spaceId 工作空间编码
     * @return 工作区元数据集合
     */
    List<Map<String, Object>> listLightRagWorkspaces(String spaceId);

    /**
     * 查询外部数据库已持久化的会话多轮历史消息。
     *
     * @param sessionId 会话ID
     * @param limit 最大返回条数
     * @return 消息列表
     */
    List<Map<String, Object>> listSessionMessages(String sessionId, int limit);

    /**
     * 清理指定会话在外部数据库中的消息记录与残留审批快照。
     *
     * @param sessionId 会话ID
     */
    void deleteSessionHistory(String sessionId);

    /**
     * 将纯文本 SKILL.md 同步物化到共享存储公共技能目录。
     *
     * @param skillCode 技能编码
     * @param skillMarkdown 技能说明正文
     */
    void syncSkillMarkdown(String skillCode, String skillMarkdown);

    /**
     * 上传并安全解压 Skill ZIP 压缩包至共享存储。
     *
     * @param skillCode 技能编码
     * @param fileName 文件名
     * @param zipBytes 压缩包字节流
     * @return 解压提取的 SKILL.md 与目录树
     */
    Map<String, Object> uploadSkillZip(String skillCode, String fileName, byte[] zipBytes);

    /**
     * 调用引擎大模型测活接口探测端到端连通性与延迟。
     *
     * @param payloadJson 包含 model 配置的请求 JSON
     * @return 测活结果字典
     */
    Map<String, Object> pingModel(String payloadJson);

    /**
     * 导出指定 LightRAG 知识库工作区的实体关系图谱拓扑节点与边。
     *
     * @param spaceId 空间编码
     * @param kbCode 知识库编码
     * @param maxNodes 最大返回节点数
     * @return 图谱拓扑快照字典
     */
    Map<String, Object> getLightRagGraph(String spaceId, String kbCode, int maxNodes);

    /**
     * 在安全门禁保护下获取沙箱文件在线预览内容。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @param filePath 文件路径
     * @return 文件预览字典
     */
    Map<String, Object> previewSandboxFile(String agentCode, String userId, String sessionId, String filePath);
}
