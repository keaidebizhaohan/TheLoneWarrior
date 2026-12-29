package com.nantian.galaxy.lonewarrior.adp.biz.client.api;

import com.alibaba.cola.dto.Response;
import com.alibaba.cola.dto.SingleResponse;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LightRagOperateCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.OpenApiChatCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.RuntimeExecuteCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.DashboardOverviewDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.KnowledgeDocDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.OpenApiChatResultDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RuntimeInspectionDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.SkillPackageDTO;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;

import java.util.function.Consumer;

/**
 * 运行态调度与可观测能力服务契约（负责组装配置并经 Nginx 负载均衡调度底层无状态 Python AI 引擎）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface AgentRuntimeServiceI {

    /**
     * 探测底层 Python AI 引擎集群健康状态及当前粘性路由命中实例。
     *
     * @param sessionId 可选粘性路由会话ID
     * @return 引擎节点诊断信息
     */
    SingleResponse<RuntimeInspectionDTO> inspectEngineHealth(String sessionId);

    /**
     * 发送跨节点停止指令，中断正在执行的 Agent 或工作流任务。
     *
     * @param cmd 包含 sessionId 与 runId 的控制命令
     * @return 操作响应
     */
    Response stopRun(RuntimeExecuteCmd cmd);

    /**
     * 在线单步调试工具中心已配置的外部 API 工具。
     *
     * @param cmd 包含 toolCode 与 inputs 的调试命令
     * @return 调试结果输出
     */
    SingleResponse<RuntimeInspectionDTO> debugTool(RuntimeExecuteCmd cmd);

    /**
     * 查询某会话在共享沙箱工作区内的文件列表。
     *
     * @param qry 包含 groupCode(agentCode)、userId、sessionId 的查询对象
     * @return 沙箱文件清单
     */
    SingleResponse<RuntimeInspectionDTO> listSandboxFiles(ResourceListQry qry);

    /**
     * 查询某智能体与用户在外部数据库及 Neo4j 中的长期记忆与图谱三元组。
     *
     * @param qry 查询条件
     * @return 长期语义记忆与Neo4j知识图谱
     */
    SingleResponse<RuntimeInspectionDTO> inspectLongTermMemory(ResourceListQry qry);

    /**
     * 手动向底层无状态记忆引擎注入一条长期记忆。
     *
     * @param cmd 记忆写入命令
     * @return 操作响应
     */
    Response ingestLongTermMemory(RuntimeExecuteCmd cmd);

    /**
     * 将平台持久化的知识库文档同步推送到底层 Python LightRAG 框架构建知识图谱与向量索引。
     *
     * @param cmd 包含 spaceId、kbCode 与可选 modelCode 的同步命令
     * @return 建图统计摘要
     */
    SingleResponse<RuntimeInspectionDTO> syncKnowledgeToLightRag(LightRagOperateCmd cmd);

    /**
     * 调用底层 LightRAG 框架执行五种模式（naive/local/global/hybrid/mix）知识检索。
     *
     * @param cmd 包含检索词、检索模式及知识库编码列表的操作命令
     * @return LightRAG 检索结论或原始上下文
     */
    SingleResponse<RuntimeInspectionDTO> queryLightRag(LightRagOperateCmd cmd);

    /**
     * 查询指定空间在底层共享存储卷中已构建完成的 LightRAG 工作区列表。
     *
     * @param spaceId 工作空间编码
     * @return 已建库的工作区列表
     */
    SingleResponse<RuntimeInspectionDTO> listLightRagWorkspaces(String spaceId);

    /**
     * 流式启动 Agent 或绑定的 DAG 工作流对话，返回可取消句柄用于 SSE 断开清理。
     *
     * @param cmd 运行参数
     * @param chunkConsumer 事件帧消费者
     * @param errorConsumer 异常回调
     * @param completeCallback 完成回调
     * @return 可关闭的上游流订阅句柄
     */
    AutoCloseable streamAgentChat(RuntimeExecuteCmd cmd,
                                  Consumer<String> chunkConsumer,
                                  Consumer<Throwable> errorConsumer,
                                  Runnable completeCallback);

    /**
     * 流式试运行独立可视化 DAG 工作流。
     *
     * @param cmd 运行参数
     * @param chunkConsumer 事件帧消费者
     * @param errorConsumer 异常回调
     * @param completeCallback 完成回调
     * @return 可关闭的上游流订阅句柄
     */
    AutoCloseable streamWorkflowRun(RuntimeExecuteCmd cmd,
                                    Consumer<String> chunkConsumer,
                                    Consumer<Throwable> errorConsumer,
                                    Runnable completeCallback);

    /**
     * 人工审批决策并从外部数据库快照跨节点流式恢复执行。
     *
     * @param cmd 审批命令
     * @param chunkConsumer 事件帧消费者
     * @param errorConsumer 异常回调
     * @param completeCallback 完成回调
     * @return 可关闭的上游流订阅句柄
     */
    AutoCloseable streamApprovalDecision(RuntimeExecuteCmd cmd,
                                         Consumer<String> chunkConsumer,
                                         Consumer<Throwable> errorConsumer,
                                         Runnable completeCallback);

    /**
     * SSE 断线重连：从外部 Redis 总线回放 afterSequence 之后的事件帧并续接实时流。
     *
     * @param sessionId 粘性路由会话ID
     * @param runId 运行实例ID
     * @param afterSequence 上次已收到的最大序号
     * @param chunkConsumer 事件帧消费者
     * @param errorConsumer 异常回调
     * @param completeCallback 完成回调
     * @return 可关闭的上游流订阅句柄
     */
    AutoCloseable reconnectStream(String sessionId,
                                  String runId,
                                  Integer afterSequence,
                                  Consumer<String> chunkConsumer,
                                  Consumer<Throwable> errorConsumer,
                                  Runnable completeCallback);

    /**
     * 上传文件到会话专属隔离沙箱工作区。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @param fileName 文件名
     * @param content 文件字节内容
     * @return 包含文件元数据的响应
     */
    SingleResponse<RuntimeInspectionDTO> uploadSandboxFile(String agentCode,
                                                           String userId,
                                                           String sessionId,
                                                           String fileName,
                                                           byte[] content);

    /**
     * 在安全门禁保护下从沙箱下载文件字节内容。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @param filePath 沙箱路径
     * @return 文件字节数组
     */
    byte[] downloadSandboxFile(String agentCode, String userId, String sessionId, String filePath);

    /**
     * 查询外部数据库持久化的会话历史消息。
     *
     * @param sessionId 会话ID
     * @param limit 最大条数
     * @return 历史消息列表
     */
    SingleResponse<RuntimeInspectionDTO> listSessionMessages(String sessionId, Integer limit);

    /**
     * 上传并安全解压 Skill ZIP 压缩包至共享存储卷，同时保存技能元数据到管理库。
     *
     * @param spaceId 空间编码
     * @param skillCode 技能编码
     * @param name 技能名称
     * @param description 技能说明
     * @param fileName 原始压缩包文件名
     * @param zipBytes 压缩包字节数组
     * @return 落库后的技能包 DTO
     */
    SingleResponse<SkillPackageDTO> uploadSkillZip(String spaceId,
                                                   String skillCode,
                                                   String name,
                                                   String description,
                                                   String fileName,
                                                   byte[] zipBytes);

    /**
     * 聚合查询工作台总览大盘指标、引擎节点分布与最近运行轨迹。
     *
     * @param spaceId 空间编码
     * @return 总览大盘DTO
     */
    SingleResponse<DashboardOverviewDTO> getDashboardOverview(String spaceId);

    /**
     * 在线探测指定大模型配置的端点连通性与首轮响应耗时。
     *
     * @param modelCode 模型唯一编码
     * @return 包含 modelPingResult 的诊断结果
     */
    SingleResponse<RuntimeInspectionDTO> pingLlmModel(String modelCode);

    /**
     * 获取指定 LightRAG 知识库工作区的实体关系图谱拓扑节点与连线快照。
     *
     * @param spaceId 空间编码
     * @param kbCode 知识库编码
     * @param maxNodes 最大返回节点数
     * @return 包含 lightRagGraph 的诊断结果
     */
    SingleResponse<RuntimeInspectionDTO> getLightRagGraph(String spaceId, String kbCode, Integer maxNodes);

    /**
     * 在沙箱安全门禁保护下读取文件在线预览内容。
     *
     * @param agentCode 智能体编码
     * @param userId 用户ID
     * @param sessionId 会话ID
     * @param filePath 文件路径
     * @return 包含 sandboxPreview 的诊断结果
     */
    SingleResponse<RuntimeInspectionDTO> previewSandboxFile(String agentCode,
                                                            String userId,
                                                            String sessionId,
                                                            String filePath);

    /**
     * 上传本地文本类文档自动解析入库，并支持可选立即构建 LightRAG 知识图谱。
     *
     * @param spaceId 空间编码
     * @param kbCode 知识库分组编码
     * @param tags 标签
     * @param autoIndex 是否自动触发 LightRAG 建图
     * @param modelCode 建图抽取使用的模型编码
     * @param fileName 原始文件名
     * @param fileBytes 文件字节数组
     * @return 落库后的知识文档 DTO
     */
    SingleResponse<KnowledgeDocDTO> uploadKnowledgeFile(String spaceId,
                                                        String kbCode,
                                                        String tags,
                                                        Boolean autoIndex,
                                                        String modelCode,
                                                        String fileName,
                                                        byte[] fileBytes);

    /**
     * 校验对外 OpenAPI 密钥并以同步 JSON 方式聚合执行智能体对话。
     *
     * @param cmd OpenAPI 对话命令
     * @return 聚合后的对话响应
     */
    SingleResponse<OpenApiChatResultDTO> executeOpenApiSyncChat(OpenApiChatCmd cmd);

    /**
     * 校验对外 OpenAPI 密钥并以 SSE 流式执行智能体对话。
     *
     * @param cmd OpenAPI 对话命令
     * @param chunkConsumer SSE 事件帧消费者
     * @param errorConsumer 异常消费者
     * @param completeCallback 完成回调
     * @return 可关闭的上游流订阅句柄
     */
    AutoCloseable streamOpenApiChat(OpenApiChatCmd cmd,
                                    Consumer<String> chunkConsumer,
                                    Consumer<Throwable> errorConsumer,
                                    Runnable completeCallback);
}
