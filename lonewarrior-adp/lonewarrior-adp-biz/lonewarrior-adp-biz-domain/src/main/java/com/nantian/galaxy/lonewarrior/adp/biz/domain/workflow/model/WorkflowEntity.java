package com.nantian.galaxy.lonewarrior.adp.biz.domain.workflow.model;

import com.nantian.galaxy.lonewarrior.adp.biz.domain.common.AdpDomainException;
import lombok.Data;

/**
 * 可视化 DAG 工作流领域实体（充血模型，纯 JDK 对象）。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
public class WorkflowEntity {

    private Long id;
    private String spaceId;
    private String workflowCode;
    private String name;
    private String description;
    private String defaultModelCode;
    private String dagDslJson;
    private Boolean published;

    /**
     * 校验 DAG DSL 结构必须包含节点声明。
     */
    public void validateAndNormalize() {
        if (this.dagDslJson == null || !this.dagDslJson.contains("\"nodes\"")) {
            throw new AdpDomainException("VALIDATION_ERROR", "工作流 DAG 定义中必须包含 nodes 节点数组");
        }
        if (this.spaceId == null || this.spaceId.trim().isEmpty()) {
            this.spaceId = "default";
        }
        if (this.published == null) {
            this.published = Boolean.TRUE;
        }
    }
}
