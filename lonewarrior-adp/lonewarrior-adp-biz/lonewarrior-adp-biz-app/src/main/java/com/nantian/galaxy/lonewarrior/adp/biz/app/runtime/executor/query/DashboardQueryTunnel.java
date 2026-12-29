package com.nantian.galaxy.lonewarrior.adp.biz.app.runtime.executor.query;

import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.data.RunRecordDTO;

import java.util.List;

/**
 * 工作台总览大盘与运行审计 CQRS 查询通道接口（由 Infrastructure 层闭环查表并映射为 DTO 返回）。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
public interface DashboardQueryTunnel {

    /**
     * 按空间编码查询按时间倒序排列的运行审计记录 DTO 列表。
     *
     * @param spaceId 空间编码
     * @return 运行审计 DTO 集合
     */
    List<RunRecordDTO> listRunsBySpace(String spaceId);
}
