package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ToolTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 工具与 MCP 插件保存写命令。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "保存工具或MCP插件命令")
public class ToolPluginSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @NotBlank(message = "工具编码不能为空")
    @Schema(description = "工具唯一编码", example = "order_query_api")
    private String toolCode;

    @NotBlank(message = "函数名不能为空")
    @Schema(description = "函数名(供LLM调用)", example = "query_order_status")
    private String name;

    @NotBlank(message = "展示名称不能为空")
    @Schema(description = "展示名称", example = "订单状态查询")
    private String displayName;

    @NotNull(message = "工具类型不能为空")
    @Schema(description = "工具类型: API / MCP", example = "API")
    private ToolTypeEnum toolType;

    @NotBlank(message = "工具描述不能为空")
    @Schema(description = "工具描述", example = "按订单号与租户查询订单明细")
    private String description;

    @NotBlank(message = "接口地址不能为空")
    @Schema(description = "API URL或MCP端点", example = "http://127.0.0.1:18080/api/orders/{tenantId}")
    private String endpointUrl;

    @Schema(description = "请求方法", example = "POST")
    private String requestMethod;

    @Schema(description = "JSON Schema入参定义", example = "{\"type\":\"object\"}")
    private String inputSchemaJson;

    @Schema(description = "参数映射规则JSON数组", example = "[]")
    private String paramMappingsJson;

    @Schema(description = "鉴权配置JSON", example = "{}")
    private String authConfigJson;

    @Schema(description = "是否开启高危人工审批", example = "false")
    private Boolean requireApproval;

    @Schema(description = "是否发布", example = "true")
    private Boolean published;
}
