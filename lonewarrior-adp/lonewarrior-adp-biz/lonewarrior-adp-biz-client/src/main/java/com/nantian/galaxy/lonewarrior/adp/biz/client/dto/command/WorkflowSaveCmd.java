package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 可视化 DAG 工作流保存写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "保存可视化DAG工作流命令")
public class WorkflowSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @NotBlank(message = "工作流编码不能为空")
    @Schema(description = "工作流唯一编码", example = "credit_eval_flow")
    private String workflowCode;

    @NotBlank(message = "工作流名称不能为空")
    @Schema(description = "工作流名称", example = "风控评分动态分支工作流")
    private String name;

    @Schema(description = "工作流描述", example = "沙箱计算评分+条件分支+LLM总结")
    private String description;

    @Schema(description = "默认模型编码", example = "mock-local")
    private String defaultModelCode;

    @NotBlank(message = "DAG编排定义不能为空")
    @Schema(description = "节点与连线完整JSON定义", example = "{\"nodes\":[],\"edges\":[]}")
    private String dagDslJson;

    @Schema(description = "是否发布", example = "true")
    private Boolean published;
}
