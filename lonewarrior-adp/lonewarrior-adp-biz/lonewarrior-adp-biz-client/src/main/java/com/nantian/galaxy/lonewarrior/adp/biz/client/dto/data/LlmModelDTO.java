package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 大模型配置数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "大模型配置DTO")
public class LlmModelDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "所属空间编码", example = "default")
    private String spaceId;

    @Schema(description = "模型唯一编码", example = "qwen-plus")
    private String modelCode;

    @Schema(description = "展示名称", example = "通义千问 Plus")
    private String name;

    @Schema(description = "供应商标识", example = "QWEN")
    private String provider;

    @Schema(description = "底层调用模型名", example = "qwen-plus")
    private String modelName;

    @Schema(description = "模型类别: CHAT / EMBEDDING", example = "CHAT")
    private String modelType;

    @Schema(description = "接口地址", example = "https://dashscope.aliyuncs.com/compatible-mode/v1")
    private String baseUrl;

    @Schema(description = "API密钥(前端展示可按需脱敏)", example = "sk-xxx")
    private String apiKey;

    @Schema(description = "上下文窗口长度", example = "32768")
    private Integer contextLength;

    @Schema(description = "最大输出Token", example = "4096")
    private Integer maxTokens;

    @Schema(description = "启用状态", example = "true")
    private Boolean enabled;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
