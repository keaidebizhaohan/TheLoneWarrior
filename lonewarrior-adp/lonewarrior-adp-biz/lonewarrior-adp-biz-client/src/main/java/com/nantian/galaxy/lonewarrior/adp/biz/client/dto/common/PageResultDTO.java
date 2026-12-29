package com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 统一分页返回体（页码从 0 开始）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Schema(description = "标准分页结果对象")
public class PageResultDTO<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "页码(从0开始)", example = "0")
    private Integer pageNumber;

    @Schema(description = "每页大小", example = "20")
    private Integer pageSize;

    @Schema(description = "总记录数", example = "42")
    private Long total;

    @Schema(description = "当前页数据集合")
    private List<T> content;
}
