package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.SkillPackageDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * 技能包 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface SkillPackageRepository extends JpaRepository<SkillPackageDO, Long> {

    /**
     * 按技能编码查询单条记录（含已逻辑删除记录）。
     *
     * @param skillCode 技能编码
     * @return 技能包DO，不存在返回 null
     */
    SkillPackageDO findBySkillCodeIs(String skillCode);

    /**
     * 按技能编码与删除状态查询单个技能包。
     *
     * @param skillCode 技能编码
     * @param deleted 删除标记
     * @return 技能包DO，不存在返回 null
     */
    SkillPackageDO findBySkillCodeIsAndDeletedIs(String skillCode, Integer deleted);

    /**
     * 查询空间下的全部技能包。
     *
     * @param spaceId 空间编码
     * @param deleted 删除标记
     * @return 技能包DO列表
     */
    List<SkillPackageDO> findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(String spaceId, Integer deleted);

    /**
     * 按编码集合查询有效技能包。
     *
     * @param skillCodes 技能编码集合
     * @param deleted 删除标记
     * @return 技能包DO列表
     */
    List<SkillPackageDO> findAllBySkillCodeInAndDeletedIs(Collection<String> skillCodes, Integer deleted);
}
