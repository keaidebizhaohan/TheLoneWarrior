package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 工作空间创建或修改写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "保存工作空间命令")
public class SpaceSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "空间编码不能为空")
    @Schema(description = "空间唯一编码", example = "finance-team")
    private String spaceCode;

    @NotBlank(message = "空间名称不能为空")
    @Schema(description = "空间名称", example = "金融风控研发空间")
    private String name;

    @NotBlank(message = "空间类型不能为空")
    @Schema(description = "空间类型: PERSONAL / TEAM", example = "TEAM")
    private String spaceType;

    @Schema(description = "空间描述", example = "存放风控智能体与工作流资产")
    private String description;

    @Schema(description = "负责人用户ID", example = "admin")
    private String ownerUserId;
}
