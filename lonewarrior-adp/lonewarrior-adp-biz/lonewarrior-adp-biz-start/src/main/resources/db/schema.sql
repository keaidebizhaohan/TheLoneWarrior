-- ============================================================================
-- LoneWarrior AI 开发管理平台 (ADP) - MySQL 8.0 数据库建库与建表 DDL
-- ============================================================================
CREATE DATABASE IF NOT EXISTS `lonewarrior_adp` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `lonewarrior_adp`;

-- 1. 工作空间表 (支持个人空间 PERSONAL 与团队组织空间 TEAM)
CREATE TABLE IF NOT EXISTS `adp_space` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `space_code` VARCHAR(64) NOT NULL COMMENT '空间唯一编码',
    `name` VARCHAR(128) NOT NULL COMMENT '空间名称',
    `space_type` VARCHAR(32) NOT NULL COMMENT '空间类型: PERSONAL / TEAM',
    `description` VARCHAR(500) DEFAULT '' COMMENT '空间描述',
    `owner_user_id` VARCHAR(64) NOT NULL COMMENT '负责人用户ID',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记: 0-正常 1-已删除',
    `created_at` DATETIME NOT NULL COMMENT '创建时间(GMT)',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间(GMT)',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_space_code` (`space_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工作空间表';

-- 2. 大模型供应商与模型配置表 (Model Hub)
CREATE TABLE IF NOT EXISTS `adp_llm_model` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `model_code` VARCHAR(64) NOT NULL COMMENT '模型唯一编码',
    `name` VARCHAR(128) NOT NULL COMMENT '展示名称',
    `provider` VARCHAR(64) NOT NULL COMMENT '供应商标识: QWEN / DEEPSEEK / OPENAI / OLLAMA / MOCK',
    `model_name` VARCHAR(128) NOT NULL COMMENT '底层调用模型ID',
    `model_type` VARCHAR(32) NOT NULL COMMENT '模型类别: CHAT / EMBEDDING / RERANK',
    `base_url` VARCHAR(500) NOT NULL COMMENT 'API 基础地址',
    `api_key` VARCHAR(500) DEFAULT '' COMMENT 'API 密钥',
    `context_length` INT NOT NULL DEFAULT 32768 COMMENT '上下文窗口长度',
    `max_tokens` INT NOT NULL DEFAULT 4096 COMMENT '单次最大输出Token',
    `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '启用状态: 1-启用 0-停用',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_model_code` (`model_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='大模型配置表';

-- 3. 工具与插件中心表 (兼容 API JSON Schema 位置映射插件与远程 MCP Server)
CREATE TABLE IF NOT EXISTS `adp_tool_plugin` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `tool_code` VARCHAR(64) NOT NULL COMMENT '工具唯一编码',
    `name` VARCHAR(128) NOT NULL COMMENT '工具英文函数名',
    `display_name` VARCHAR(128) NOT NULL COMMENT '工具中文展示名',
    `tool_type` VARCHAR(32) NOT NULL COMMENT '工具类型: API / MCP',
    `description` VARCHAR(1000) NOT NULL COMMENT '工具语义描述(供大模型选型)',
    `endpoint_url` VARCHAR(500) NOT NULL COMMENT 'HTTP API URL(含路径占位符) 或 MCP Endpoint',
    `request_method` VARCHAR(16) NOT NULL DEFAULT 'POST' COMMENT 'HTTP请求方法',
    `input_schema_json` TEXT COMMENT 'JSON Schema 入参结构定义',
    `param_mappings_json` TEXT COMMENT 'API 参数映射规则数组(header/path/query/body, fixed/quote)',
    `auth_config_json` TEXT COMMENT '鉴权配置JSON(NONE/BEARER/API_KEY)',
    `require_approval` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否需要高危人工审批',
    `published` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否已发布到空间市场',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tool_code` (`tool_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工具与MCP插件表';

-- 4. 技能中心表 (Skill Hub: SKILL.md 提示词规范与脚本目录树管理)
CREATE TABLE IF NOT EXISTS `adp_skill_package` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `skill_code` VARCHAR(64) NOT NULL COMMENT '技能唯一编码',
    `name` VARCHAR(128) NOT NULL COMMENT '技能展示名',
    `description` VARCHAR(1000) DEFAULT '' COMMENT '技能说明',
    `skill_markdown` MEDIUMTEXT NOT NULL COMMENT 'SKILL.md 核心规范正文',
    `file_tree_json` TEXT COMMENT '技能包文件目录树JSON',
    `published` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否已发布',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_skill_code` (`skill_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技能包管理表';

-- 5. 知识库条目表 (供 Agent 与工作流 RAG 上下文检索注入)
CREATE TABLE IF NOT EXISTS `adp_knowledge_doc` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `kb_code` VARCHAR(64) NOT NULL COMMENT '知识库分组编码',
    `title` VARCHAR(256) NOT NULL COMMENT '文档标题',
    `content` MEDIUMTEXT NOT NULL COMMENT '知识文本内容',
    `tags` VARCHAR(256) DEFAULT '' COMMENT '标签',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_kb_code` (`kb_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文档表';

-- 6. 可视化 DAG 工作流编排表 (VueFlow 画布 JSON DSL -> Python LangGraph 动态编译)
CREATE TABLE IF NOT EXISTS `adp_workflow` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `workflow_code` VARCHAR(64) NOT NULL COMMENT '工作流唯一编码',
    `name` VARCHAR(128) NOT NULL COMMENT '工作流名称',
    `description` VARCHAR(1000) DEFAULT '' COMMENT '工作流描述',
    `default_model_code` VARCHAR(64) DEFAULT '' COMMENT '默认绑定的LLM模型编码',
    `dag_dsl_json` MEDIUMTEXT NOT NULL COMMENT '节点(nodes)与连线(edges)完整DAG JSON定义',
    `published` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '发布状态',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_workflow_code` (`workflow_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='可视化DAG工作流定义表';

-- 7. 智能体应用表 (对标原 ADP AgentDo 全量能力：ReAct / Workflow / 主从多Agent / 沙箱 / 长期记忆)
CREATE TABLE IF NOT EXISTS `adp_agent_app` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `agent_code` VARCHAR(64) NOT NULL COMMENT '智能体唯一编码',
    `name` VARCHAR(128) NOT NULL COMMENT '智能体名称',
    `description` VARCHAR(1000) DEFAULT '' COMMENT '应用简介',
    `icon` VARCHAR(256) DEFAULT '' COMMENT '图标标识',
    `agent_type` VARCHAR(32) NOT NULL COMMENT '类型: REACT_AGENT / WORKFLOW_AGENT / MULTI_AGENT',
    `status` VARCHAR(32) NOT NULL DEFAULT 'DRAFT' COMMENT '状态: DRAFT / PUBLISHED / OFFLINE',
    `model_code` VARCHAR(64) NOT NULL COMMENT '主模型编码',
    `system_prompt` MEDIUMTEXT COMMENT '系统提示词',
    `welcome_message` VARCHAR(1000) DEFAULT '' COMMENT '开场欢迎语',
    `suggested_questions_json` TEXT COMMENT '推荐问题JSON数组',
    `tool_codes_json` TEXT COMMENT '绑定的API/MCP工具编码JSON数组',
    `skill_codes_json` TEXT COMMENT '绑定的Skill编码JSON数组',
    `kb_codes_json` TEXT COMMENT '绑定的知识库编码JSON数组',
    `workflow_code` VARCHAR(64) DEFAULT '' COMMENT '绑定的工作流编码(WORKFLOW_AGENT模式)',
    `sub_agent_codes_json` TEXT COMMENT '绑定的子智能体编码JSON数组(MULTI_AGENT模式)',
    `sandbox_enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否开启代码与文件沙箱',
    `sandbox_approval_required` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '沙箱执行是否开启人工审批',
    `long_term_memory_enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否开启外部长期记忆(DB+Neo4j)',
    `variables_json` TEXT COMMENT '会话变量定义JSON',
    `api_key` VARCHAR(128) DEFAULT '' COMMENT '对外OpenAPI调用鉴权密钥',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_agent_code` (`agent_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='智能体应用表';

-- 8. 对话会话表 (管理平台会话元数据索引)
CREATE TABLE IF NOT EXISTS `adp_chat_session` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `session_code` VARCHAR(64) NOT NULL COMMENT '全局会话ID(对应Engine侧session_id及Nginx Sticky路由键)',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `agent_code` VARCHAR(64) NOT NULL COMMENT '关联智能体或工作流编码',
    `user_id` VARCHAR(64) NOT NULL COMMENT '所属用户ID',
    `title` VARCHAR(256) NOT NULL COMMENT '会话标题',
    `pinned` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否置顶',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_session_code` (`session_code`),
    KEY `idx_agent_user` (`agent_code`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='对话会话表';

-- 9. 运行遥测与审计记录表 (大盘监控、集群节点命中统计与OpenAPI调用审计)
CREATE TABLE IF NOT EXISTS `adp_run_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `run_id` VARCHAR(64) NOT NULL COMMENT '运行唯一ID',
    `space_id` VARCHAR(64) NOT NULL COMMENT '所属空间编码',
    `target_type` VARCHAR(32) NOT NULL COMMENT '运行目标类型: AGENT / WORKFLOW / OPEN_API',
    `target_code` VARCHAR(64) NOT NULL COMMENT '智能体或工作流编码',
    `session_id` VARCHAR(64) NOT NULL COMMENT '关联会话ID',
    `user_id` VARCHAR(64) NOT NULL COMMENT '触发用户ID',
    `engine_node_id` VARCHAR(64) DEFAULT '' COMMENT '实际执行该任务的无状态Python节点ID',
    `status` VARCHAR(32) NOT NULL COMMENT '运行状态: SUCCESS / ERROR',
    `duration_ms` BIGINT NOT NULL DEFAULT 0 COMMENT '端到端运行耗时(毫秒)',
    `tool_call_count` INT NOT NULL DEFAULT 0 COMMENT '工具与沙箱调用总次数',
    `estimated_tokens` INT NOT NULL DEFAULT 0 COMMENT '估算消耗Token数',
    `query_preview` VARCHAR(500) DEFAULT '' COMMENT '输入请求摘要',
    `error_message` VARCHAR(1000) DEFAULT '' COMMENT '异常诊断信息',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    `created_at` DATETIME NOT NULL COMMENT '创建时间',
    `updated_at` DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_space_created` (`space_id`, `created_at`),
    KEY `idx_run_id` (`run_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运行遥测与审计记录表';
