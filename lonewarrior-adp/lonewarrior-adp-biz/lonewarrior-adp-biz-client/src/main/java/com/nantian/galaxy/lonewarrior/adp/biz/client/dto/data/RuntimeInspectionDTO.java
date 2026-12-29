package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 运行时沙箱文件与长期记忆/引擎状态展示对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "运行时引擎与沙箱/记忆综合DTO")
public class RuntimeInspectionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "命中的Python无状态引擎节点ID", example = "engine-node-1")
    private String engineNodeId;

    @Schema(description = "引擎健康状态", example = "UP")
    private String engineStatus;

    @Schema(description = "沙箱隔离模式", example = "docker_shared")
    private String sandboxMode;

    @Schema(description = "沙箱文件清单")
    private List<Map<String, Object>> sandboxFiles;

    @Schema(description = "外部语义长期记忆列表")
    private List<Map<String, Object>> semanticMemories;

    @Schema(description = "外部Neo4j知识图谱三元组列表")
    private List<Map<String, Object>> graphTriples;

    @Schema(description = "在线工具调试输出文本", example = "{\"status\":\"ok\"}")
    private String debugResult;

    @Schema(description = "LightRAG多模式知识图谱检索结果或建图摘要", example = "检索完成")
    private String lightRagAnswer;

    @Schema(description = "共享存储中已构建的LightRAG知识库工作区列表")
    private List<Map<String, Object>> lightRagWorkspaces;

    @Schema(description = "外部数据库持久化的会话历史消息列表")
    private List<Map<String, Object>> sessionMessages;

    @Schema(description = "沙箱文件上传返回的元数据")
    private Map<String, Object> uploadedFile;

    @Schema(description = "大模型连通测活返回结果")
    private Map<String, Object> modelPingResult;

    @Schema(description = "LightRAG知识图谱实体与关系连线拓扑快照")
    private Map<String, Object> lightRagGraph;

    @Schema(description = "沙箱文件安全在线预览结果")
    private Map<String, Object> sandboxPreview;
}
