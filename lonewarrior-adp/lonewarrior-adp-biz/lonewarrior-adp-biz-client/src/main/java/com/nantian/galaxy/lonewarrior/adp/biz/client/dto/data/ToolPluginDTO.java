package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ToolTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 工具与 MCP 插件数据传输对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "工具与MCP插件DTO")
public class ToolPluginDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID", example = "1")
    private Long id;

    @Schema(description = "空间编码", example = "default")
    private String spaceId;

    @Schema(description = "工具唯一编码", example = "order_query_api")
    private String toolCode;

    @Schema(description = "函数名", example = "query_order_status")
    private String name;

    @Schema(description = "展示名称", example = "订单状态查询接口")
    private String displayName;

    @Schema(description = "工具类型: API / MCP", example = "API")
    private ToolTypeEnum toolType;

    @Schema(description = "工具语义说明", example = "根据租户与订单号查询实时履约状态")
    private String description;

    @Schema(description = "接口地址或MCP端点", example = "http://127.0.0.1:18080/api/orders/{tenantId}")
    private String endpointUrl;

    @Schema(description = "请求方法", example = "POST")
    private String requestMethod;

    @Schema(description = "入参JSON Schema", example = "{\"type\":\"object\"}")
    private String inputSchemaJson;

    @Schema(description = "参数映射规则JSON数组", example = "[]")
    private String paramMappingsJson;

    @Schema(description = "鉴权配置JSON", example = "{}")
    private String authConfigJson;

    @Schema(description = "是否需要人工审批", example = "false")
    private Boolean requireApproval;

    @Schema(description = "是否已发布", example = "true")
    private Boolean published;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
