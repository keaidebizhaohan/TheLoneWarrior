package com.nantian.galaxy.lonewarrior.adp.biz.start.config;

import com.nantian.galaxy.lonewarrior.adp.biz.client.api.AgentAppServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.PlatformResourceServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.api.WorkflowServiceI;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.AgentAppSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.KnowledgeDocSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.LlmModelSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.SkillPackageSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.SpaceSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.ToolPluginSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.command.WorkflowSaveCmd;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentStatusEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.AgentTypeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.common.ToolTypeEnum;
import com.nantian.galaxy.lonewarrior.adp.biz.client.dto.query.ResourceListQry;
import org.apache.commons.collections4.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * 首次启动自动灌入开箱即用的演示空间、模型、复杂参数映射API插件、Skill、DAG工作流与智能体种子数据。
 *
 * @author LoneWarrior
 * @date 2026/12/25
 */
@Component
public class DemoSeedDataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DemoSeedDataInitializer.class);

    private final PlatformResourceServiceI resourceService;
    private final WorkflowServiceI workflowService;
    private final AgentAppServiceI agentAppService;

    public DemoSeedDataInitializer(PlatformResourceServiceI resourceService,
                                   WorkflowServiceI workflowService,
                                   AgentAppServiceI agentAppService) {
        this.resourceService = resourceService;
        this.workflowService = workflowService;
        this.agentAppService = agentAppService;
    }

    @Override
    public void run(String... args) {
        if (CollectionUtils.isNotEmpty(resourceService.listSpaces(new ResourceListQry()).getData())) {
            return;
        }
        logger.info("检测到空库，正在初始化 LoneWarrior ADP 开箱演示资产...");

        SpaceSaveCmd space = new SpaceSaveCmd();
        space.setSpaceCode("default");
        space.setName("核心AI工程空间");
        space.setSpaceType("TEAM");
        space.setDescription("默认企业级多智能体与可视化工作流研发空间");
        space.setOwnerUserId("admin");
        resourceService.saveSpace(space);

        LlmModelSaveCmd mockModel = new LlmModelSaveCmd();
        mockModel.setSpaceId("default");
        mockModel.setModelCode("mock-local");
        mockModel.setName("内置离线沙箱联调模型 (免API Key)");
        mockModel.setProvider("MOCK");
        mockModel.setModelName("mock-langgraph-v1");
        mockModel.setModelType("CHAT");
        mockModel.setBaseUrl("mock://local");
        mockModel.setEnabled(Boolean.TRUE);
        resourceService.saveLlmModel(mockModel);

        LlmModelSaveCmd qwenModel = new LlmModelSaveCmd();
        qwenModel.setSpaceId("default");
        qwenModel.setModelCode("qwen-plus");
        qwenModel.setName("通义千问 Qwen-Plus (OpenAI兼容)");
        qwenModel.setProvider("QWEN");
        qwenModel.setModelName("qwen-plus");
        qwenModel.setModelType("CHAT");
        qwenModel.setBaseUrl("https://dashscope.aliyuncs.com/compatible-mode/v1");
        qwenModel.setEnabled(Boolean.TRUE);
        resourceService.saveLlmModel(qwenModel);

        ToolPluginSaveCmd apiTool = new ToolPluginSaveCmd();
        apiTool.setSpaceId("default");
        apiTool.setToolCode("engine_health_probe");
        apiTool.setName("probe_engine_node");
        apiTool.setDisplayName("探测无状态引擎集群节点");
        apiTool.setToolType(ToolTypeEnum.API);
        apiTool.setDescription("探测当前Nginx一致性哈希粘性路由命中的Python无状态实例状态");
        apiTool.setEndpointUrl("http://127.0.0.1:8001/api/v1/health");
        apiTool.setRequestMethod("GET");
        apiTool.setInputSchemaJson("{\"type\":\"object\",\"properties\":{}}");
        apiTool.setParamMappingsJson("[]");
        apiTool.setRequireApproval(Boolean.FALSE);
        resourceService.saveToolPlugin(apiTool);

        SkillPackageSaveCmd skill = new SkillPackageSaveCmd();
        skill.setSpaceId("default");
        skill.setSkillCode("sandbox-data-analyst");
        skill.setName("沙箱数据分析与报表生成规范");
        skill.setDescription("指导智能体在隔离沙箱内读取上传CSV并产出可供下载的汇总报告");
        skill.setSkillMarkdown("# 沙箱数据分析规范\n1. 用户上传的文件位于 `/workspace/`。\n2. 生成报表后保存至 `/workspace/report.csv` 以触发下载卡片。");
        resourceService.saveSkillPackage(skill);

        KnowledgeDocSaveCmd kb = new KnowledgeDocSaveCmd();
        kb.setSpaceId("default");
        kb.setKbCode("arch-spec");
        kb.setTitle("无状态引擎与Nginx粘性路由架构规范");
        kb.setContent("Python引擎节点完全无状态：短期会话与审批快照存外部PostgreSQL，跨节点停止与重连走Redis，图谱记忆存Neo4j，Nginx按X-Session-Id做一致性哈希。");
        kb.setTags("nginx,langgraph,stateless");
        resourceService.addKnowledgeDoc(kb);

        WorkflowSaveCmd wf = new WorkflowSaveCmd();
        wf.setSpaceId("default");
        wf.setWorkflowCode("credit_eval_flow");
        wf.setName("智能风控沙箱评分与条件分支工作流");
        wf.setDescription("Start -> 沙箱Python计算评级 -> Condition分支 -> LLM生成授信意见 -> End");
        wf.setDefaultModelCode("mock-local");
        wf.setPublished(Boolean.TRUE);
        wf.setDagDslJson("""
                {
                  "nodes": [
                    {"node_id": "n_start", "node_type": "start", "label": "输入客户分数", "position": {"x": 60, "y": 160}},
                    {"node_id": "n_calc", "node_type": "code_sandbox", "label": "沙箱计算客户等级", "output_key": "tier", "python_code": "import os, json\\nctx = json.loads(os.environ.get('WORKFLOW_CONTEXT_JSON', '{}'))\\nscore = int(ctx.get('score', 85))\\nprint('VIP' if score >= 80 else 'STANDARD')", "position": {"x": 300, "y": 160}},
                    {"node_id": "n_cond", "node_type": "condition", "label": "VIP条件路由", "branches": [{"branch_id": "b1", "variable_key": "tier", "operator": "equals", "expected_value": "VIP", "target_node_id": "n_vip_llm"}], "default_target_node_id": "n_std_end", "position": {"x": 560, "y": 160}},
                    {"node_id": "n_vip_llm", "node_type": "llm", "label": "LLM生成VIP授信方案", "prompt_template": "客户评分为 {score}，等级 {tier}，请给出优先授信方案", "output_key": "advice", "position": {"x": 820, "y": 80}},
                    {"node_id": "n_vip_end", "node_type": "end", "label": "输出VIP结果", "answer_template": "【VIP通道】评级={tier} | 授信建议：{advice}", "position": {"x": 1080, "y": 80}},
                    {"node_id": "n_std_end", "node_type": "end", "label": "输出标准结果", "answer_template": "【标准通道】评级={tier}，按常规额度审批", "position": {"x": 820, "y": 260}}
                  ],
                  "edges": [
                    {"source_node_id": "n_start", "target_node_id": "n_calc"},
                    {"source_node_id": "n_calc", "target_node_id": "n_cond"},
                    {"source_node_id": "n_cond", "target_node_id": "n_vip_llm"},
                    {"source_node_id": "n_cond", "target_node_id": "n_std_end"},
                    {"source_node_id": "n_vip_llm", "target_node_id": "n_vip_end"}
                  ]
                }
                """);
        workflowService.saveWorkflow(wf);

        AgentAppSaveCmd agent = new AgentAppSaveCmd();
        agent.setSpaceId("default");
        agent.setAgentCode("ops-copilot");
        agent.setName("全能研发与沙箱分析智能体");
        agent.setDescription("基于 LangGraph 的企业级无状态智能体，集成隔离代码沙箱、外部长期记忆、API 插件与技能规范");
        agent.setAgentType(AgentTypeEnum.REACT_AGENT);
        agent.setStatus(AgentStatusEnum.PUBLISHED);
        agent.setModelCode("mock-local");
        agent.setSystemPrompt("你是 LoneWarrior 平台的核心工程助手，擅长使用沙箱分析文件、调用外部API工具并沉淀长期记忆。");
        agent.setWelcomeMessage("你好！我是运行在无状态 LangGraph 引擎上的全能助手。你可以直接提问，或输入 `[RUN_PYTHON: print(21*2)]` 体验沙箱代码执行！");
        agent.setSuggestedQuestionsJson("[\"请介绍平台的无状态架构规范\",\"[RUN_PYTHON: from pathlib import Path; Path('demo.txt').write_text('Hello Sandbox'); print('Generated demo.txt')]\",\"[CALL_TOOL: probe_engine_node {}]\"]");
        agent.setToolCodesJson("[\"engine_health_probe\"]");
        agent.setSkillCodesJson("[\"sandbox-data-analyst\"]");
        agent.setKbCodesJson("[\"arch-spec\"]");
        agent.setSandboxEnabled(Boolean.TRUE);
        agent.setSandboxApprovalRequired(Boolean.FALSE);
        agent.setLongTermMemoryEnabled(Boolean.TRUE);
        agentAppService.saveAgentApp(agent);
    }
}
