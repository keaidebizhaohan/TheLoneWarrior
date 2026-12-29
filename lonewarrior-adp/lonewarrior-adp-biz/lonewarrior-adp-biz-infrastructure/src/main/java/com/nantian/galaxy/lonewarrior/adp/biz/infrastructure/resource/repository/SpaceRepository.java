package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SpaceDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 工作空间 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface SpaceRepository extends JpaRepository<SpaceDO, Long> {

    /**
     * 按空间编码与删除状态查询空间。
     *
     * @param spaceCode 空间编码
     * @param deleted 删除标记
     * @return 空间DO，不存在返回 null
     */
    SpaceDO findBySpaceCodeIsAndDeletedIs(String spaceCode, Integer deleted);

    /**
     * 查询未删除的空间集合。
     *
     * @param deleted 删除标记
     * @return 空间DO列表
     */
    List<SpaceDO> findAllByDeletedIsOrderByIdAsc(Integer deleted);
}
