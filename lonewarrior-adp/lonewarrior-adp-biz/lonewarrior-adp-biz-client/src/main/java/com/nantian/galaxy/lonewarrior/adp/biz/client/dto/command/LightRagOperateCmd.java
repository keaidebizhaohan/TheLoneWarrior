package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * LightRAG 知识图谱框架索引同步与多模式检索操作命令。
 *
 * @author LoneWarrior
 * @date 2026/12/26
 */
@Data
@Schema(description = "LightRAG知识库建图与多模式检索命令")
public class LightRagOperateCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "工作空间编码", example = "default")
    private String spaceId;

    @Schema(description = "单库同步时的目标知识库编码", example = "arch_spec_kb")
    private String kbCode;

    @Schema(description = "多库联合检索时的知识库编码集合")
    private List<String> kbCodes;

    @Schema(description = "检索问题文本", example = "Nginx粘性路由是如何工作的？")
    private String query;

    @Schema(description = "检索模式(naive/local/global/hybrid/mix)", example = "hybrid")
    private String mode;

    @Schema(description = "实体关系抽取或总结所用的大模型编码(可选)", example = "qwen-plus")
    private String modelCode;

    @Schema(description = "是否仅返回原始图谱与文本切片上下文", example = "false")
    private Boolean onlyNeedContext;

    @Schema(description = "图谱候选召回数量上限", example = "20")
    private Integer topK;
}
