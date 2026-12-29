package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.ToolPluginDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * 工具与 MCP 插件 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface ToolPluginRepository extends JpaRepository<ToolPluginDO, Long> {

    /**
     * 按工具编码查询单条记录（含已逻辑删除记录）。
     *
     * @param toolCode 工具编码
     * @return 工具DO，不存在返回 null
     */
    ToolPluginDO findByToolCodeIs(String toolCode);

    /**
     * 按工具编码与删除状态查询单个工具。
     *
     * @param toolCode 工具编码
     * @param deleted 删除标记
     * @return 工具DO，不存在返回 null
     */
    ToolPluginDO findByToolCodeIsAndDeletedIs(String toolCode, Integer deleted);

    /**
     * 查询空间下的全部工具插件。
     *
     * @param spaceId 空间编码
     * @param deleted 删除标记
     * @return 工具DO列表
     */
    List<ToolPluginDO> findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(String spaceId, Integer deleted);

    /**
     * 按编码集合查询有效工具。
     *
     * @param toolCodes 工具编码集合
     * @param deleted 删除标记
     * @return 工具DO列表
     */
    List<ToolPluginDO> findAllByToolCodeInAndDeletedIs(Collection<String> toolCodes, Integer deleted);
}
