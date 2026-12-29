package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 大模型配置保存写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "保存大模型配置命令")
public class LlmModelSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @NotBlank(message = "模型编码不能为空")
    @Schema(description = "模型唯一编码", example = "deepseek-v3")
    private String modelCode;

    @NotBlank(message = "展示名称不能为空")
    @Schema(description = "展示名称", example = "DeepSeek-V3")
    private String name;

    @NotBlank(message = "供应商不能为空")
    @Schema(description = "供应商标识", example = "DEEPSEEK")
    private String provider;

    @NotBlank(message = "底层模型名不能为空")
    @Schema(description = "底层调用模型名", example = "deepseek-chat")
    private String modelName;

    @Schema(description = "模型类别: CHAT / EMBEDDING", example = "CHAT")
    private String modelType;

    @NotBlank(message = "接口地址不能为空")
    @Schema(description = "OpenAI兼容API地址", example = "https://api.deepseek.com/v1")
    private String baseUrl;

    @Schema(description = "API密钥", example = "sk-xxxx")
    private String apiKey;

    @Schema(description = "上下文窗口长度", example = "65536")
    private Integer contextLength;

    @Schema(description = "最大输出Token", example = "4096")
    private Integer maxTokens;

    @Schema(description = "是否启用", example = "true")
    private Boolean enabled;
}
