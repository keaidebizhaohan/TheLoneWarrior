package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.runtime.dataobject.RunRecordDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 运行遥测审计记录 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/27
 */
public interface RunRecordRepository extends JpaRepository<RunRecordDO, Long> {

    /**
     * 按空间编码与删除标记倒序查询运行审计记录。
     *
     * @param spaceId 空间编码
     * @param deleted 删除标记
     * @return 审计DO列表
     */
    List<RunRecordDO> findAllBySpaceIdIsAndDeletedIsOrderByCreatedAtDesc(String spaceId, Integer deleted);
}
