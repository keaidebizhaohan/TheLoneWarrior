package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.resource.dataobject.KnowledgeDocDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * 知识库文档 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface KnowledgeDocRepository extends JpaRepository<KnowledgeDocDO, Long> {

    /**
     * 按主键与删除标记查询单个文档。
     *
     * @param id 主键ID
     * @param deleted 删除标记
     * @return 文档DO，不存在返回 null
     */
    KnowledgeDocDO findByIdIsAndDeletedIs(Long id, Integer deleted);

    /**
     * 查询空间下的全部知识文档。
     *
     * @param spaceId 空间编码
     * @param deleted 删除标记
     * @return 文档DO列表
     */
    List<KnowledgeDocDO> findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(String spaceId, Integer deleted);

    /**
     * 按知识库编码集合查询有效文档。
     *
     * @param kbCodes 知识库编码集合
     * @param deleted 删除标记
     * @return 文档DO列表
     */
    List<KnowledgeDocDO> findAllByKbCodeInAndDeletedIs(Collection<String> kbCodes, Integer deleted);
}
