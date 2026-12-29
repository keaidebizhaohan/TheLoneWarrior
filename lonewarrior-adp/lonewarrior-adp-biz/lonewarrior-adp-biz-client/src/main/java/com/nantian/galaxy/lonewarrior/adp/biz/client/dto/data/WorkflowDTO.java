package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 可视化 DAG 工作流数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "可视化DAG工作流DTO")
public class WorkflowDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "工作流唯一编码", example = "credit_eval_flow")
    private String workflowCode;

    @Schema(description = "工作流名称", example = "智能风控授信评估流")
    private String name;

    @Schema(description = "工作流描述", example = "结合沙箱评分与条件分支生成授信报告")
    private String description;

    @Schema(description = "默认模型编码", example = "mock-local")
    private String defaultModelCode;

    @Schema(description = "完整DAG节点与连线JSON定义", example = "{\"nodes\":[],\"edges\":[]}")
    private String dagDslJson;

    @Schema(description = "是否已发布", example = "true")
    private Boolean published;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
