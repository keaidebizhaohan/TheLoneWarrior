package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.LlmModelDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 大模型配置 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface LlmModelRepository extends JpaRepository<LlmModelDO, Long> {

    /**
     * 按模型编码查询单条记录（含已逻辑删除记录）。
     *
     * @param modelCode 模型编码
     * @return 模型DO，不存在返回 null
     */
    LlmModelDO findByModelCodeIs(String modelCode);

    /**
     * 按模型编码与删除状态查询模型。
     *
     * @param modelCode 模型编码
     * @param deleted 删除标记
     * @return 模型DO，不存在返回 null
     */
    LlmModelDO findByModelCodeIsAndDeletedIs(String modelCode, Integer deleted);

    /**
     * 查询空间下的模型列表。
     *
     * @param spaceId 空间编码
     * @param deleted 删除标记
     * @return 模型DO列表
     */
    List<LlmModelDO> findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(String spaceId, Integer deleted);
}
