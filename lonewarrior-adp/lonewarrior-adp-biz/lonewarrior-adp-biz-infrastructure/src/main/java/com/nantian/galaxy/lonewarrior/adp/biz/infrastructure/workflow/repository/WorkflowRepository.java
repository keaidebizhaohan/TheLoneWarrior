package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.repository;

import com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.workflow.dataobject.WorkflowDO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 可视化工作流 JPA 数据仓库。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
public interface WorkflowRepository extends JpaRepository<WorkflowDO, Long> {

    /**
     * 按工作流编码查询单条记录（包含已逻辑删除记录，用于同编码重建复用主键）。
     *
     * @param workflowCode 工作流编码
     * @return 工作流DO，不存在返回 null
     */
    WorkflowDO findByWorkflowCodeIs(String workflowCode);

    /**
     * 按工作流编码与删除标记查询单个工作流。
     *
     * @param workflowCode 工作流编码
     * @param deleted 删除标记
     * @return 工作流DO，不存在返回 null
     */
    WorkflowDO findByWorkflowCodeIsAndDeletedIs(String workflowCode, Integer deleted);

    /**
     * 查询空间下的全部工作流。
     *
     * @param spaceId 空间编码
     * @param deleted 删除标记
     * @return 工作流DO列表
     */
    List<WorkflowDO> findAllBySpaceIdIsAndDeletedIsOrderByUpdatedAtDesc(String spaceId, Integer deleted);
}
