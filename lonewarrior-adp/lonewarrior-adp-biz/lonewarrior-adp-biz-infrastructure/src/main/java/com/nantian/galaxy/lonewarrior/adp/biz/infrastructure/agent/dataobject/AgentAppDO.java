package com.nantian.galaxy.lonewarrior.adp.biz.infrastructure.agent.dataobject;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.util.Date;

/**
 * 智能体应用表数据对象。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Data
@Entity
@Table(name = "adp_agent_app")
@EntityListeners(AuditingEntityListener.class)
public class AgentAppDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "space_id", nullable = false, length = 64)
    private String spaceId = "default";

    @Column(name = "agent_code", nullable = false, unique = true, length = 64)
    private String agentCode;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "description", length = 1000)
    private String description = "";

    @Column(name = "icon", length = 256)
    private String icon = "robot";

    @Column(name = "agent_type", nullable = false, length = 32)
    private String agentType = "REACT_AGENT";

    @Column(name = "status", nullable = false, length = 32)
    private String status = "DRAFT";

    @Column(name = "model_code", nullable = false, length = 64)
    private String modelCode;

    @Lob
    @Column(name = "system_prompt")
    private String systemPrompt = "";

    @Column(name = "welcome_message", length = 1000)
    private String welcomeMessage = "";

    @Lob
    @Column(name = "suggested_questions_json")
    private String suggestedQuestionsJson = "[]";

    @Lob
    @Column(name = "tool_codes_json")
    private String toolCodesJson = "[]";

    @Lob
    @Column(name = "skill_codes_json")
    private String skillCodesJson = "[]";

    @Lob
    @Column(name = "kb_codes_json")
    private String kbCodesJson = "[]";

    @Column(name = "workflow_code", length = 64)
    private String workflowCode = "";

    @Lob
    @Column(name = "sub_agent_codes_json")
    private String subAgentCodesJson = "[]";

    @Column(name = "sandbox_enabled", nullable = false)
    private Boolean sandboxEnabled = Boolean.TRUE;

    @Column(name = "sandbox_approval_required", nullable = false)
    private Boolean sandboxApprovalRequired = Boolean.FALSE;

    @Column(name = "long_term_memory_enabled", nullable = false)
    private Boolean longTermMemoryEnabled = Boolean.TRUE;

    @Lob
    @Column(name = "variables_json")
    private String variablesJson = "{}";

    @Column(name = "api_key", length = 128)
    private String apiKey = "";

    @Column(name = "deleted", nullable = false)
    private Integer deleted = 0;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Date createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Date updatedAt;
}
