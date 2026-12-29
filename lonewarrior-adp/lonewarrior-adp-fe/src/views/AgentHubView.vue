<template>
  <div class="page-card">
    <div
      style="
        display: flex;
        flex-wrap: wrap;
        justify-content: space-between;
        align-items: flex-start;
        gap: 12px;
        margin-bottom: 16px;
      "
    >
      <div>
        <h2 style="margin: 0; font-size: 19px; font-weight: 700">智能体应用中心 (Agent Studio &amp; OpenAPI Hub)</h2>
        <div style="color: #64748b; font-size: 13px; margin-top: 4px">
          统一编排自主 ReAct 智能体、DAG 工作流智能体与主从 Multi-Agent，支持一键克隆与对外 OpenAPI 密钥签发
        </div>
      </div>
      <div style="display: flex; gap: 10px; flex-wrap: wrap">
        <a-input-search
          v-model:value="keyword"
          placeholder="搜索智能体名称或编码"
          style="width: 240px"
          allowClear
          @search="loadAgents"
        />
        <a-button type="primary" @click="openEditor()">+ 新建智能体</a-button>
      </div>
    </div>

    <!-- 胶囊筛选栏 -->
    <div
      style="
        display: flex;
        flex-wrap: wrap;
        justify-content: space-between;
        align-items: center;
        gap: 10px;
        padding-bottom: 16px;
        margin-bottom: 18px;
        border-bottom: 1px solid #f1f5f9;
      "
    >
      <div style="display: flex; flex-wrap: wrap; gap: 8px">
        <span
          v-for="opt in typeFilterOptions"
          :key="opt.value"
          :class="['filter-pill', filterType === opt.value ? 'active' : '']"
          @click="filterType = opt.value"
        >
          {{ opt.label }}
          <span style="opacity: 0.8">({{ countByType(opt.value) }})</span>
        </span>
      </div>

      <a-radio-group v-model:value="filterStatus" size="small" button-style="solid">
        <a-radio-button value="ALL">全部状态</a-radio-button>
        <a-radio-button value="PUBLISHED">已上线</a-radio-button>
        <a-radio-button value="DRAFT">草稿</a-radio-button>
        <a-radio-button value="OFFLINE">已下线</a-radio-button>
      </a-radio-group>
    </div>

    <a-empty v-if="filteredAgents.length === 0" description="当前筛选条件下暂无智能体应用" />

    <a-row :gutter="[16, 16]">
      <a-col v-for="item in filteredAgents" :key="item.agentCode" :xs="24" :md="12" :xl="8">
        <a-card class="lw-hover-card" style="height: 100%" :bodyStyle="{ padding: '18px' }">
          <!-- 头部图标 + 名称 + 状态 -->
          <div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 10px">
            <div style="display: flex; gap: 12px; align-items: center; min-width: 0">
              <div
                :style="{
                  width: '42px',
                  height: '42px',
                  borderRadius: '11px',
                  background: agentBadgeGradient(item.agentType),
                  color: '#fff',
                  fontWeight: 700,
                  fontSize: '13px',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0,
                }"
              >
                {{ agentBadgeShort(item.agentType) }}
              </div>
              <div style="min-width: 0">
                <div
                  style="
                    font-weight: 700;
                    font-size: 15.5px;
                    color: #0f172a;
                    overflow: hidden;
                    text-overflow: ellipsis;
                    white-space: nowrap;
                  "
                >
                  {{ item.name }}
                </div>
                <div style="font-size: 12px; color: #64748b">
                  <code>{{ item.agentCode }}</code> · {{ agentTypeLabel(item.agentType) }}
                </div>
              </div>
            </div>

            <a-tag
              :color="item.status === 'PUBLISHED' ? 'success' : item.status === 'OFFLINE' ? 'default' : 'warning'"
              style="margin: 0"
            >
              {{ item.status === 'PUBLISHED' ? '已上线' : item.status === 'OFFLINE' ? '已下线' : '草稿' }}
            </a-tag>
          </div>

          <p
            style="
              color: #475569;
              font-size: 13px;
              line-height: 1.55;
              margin: 12px 0;
              min-height: 40px;
              display: -webkit-box;
              -webkit-line-clamp: 2;
              -webkit-box-orient: vertical;
              overflow: hidden;
            "
          >
            {{ item.description || '暂无应用简介' }}
          </p>

          <!-- 挂载能力胶囊 -->
          <div style="display: flex; flex-wrap: wrap; gap: 6px; margin-bottom: 16px">
            <a-tag color="purple">模型: {{ item.modelCode }}</a-tag>
            <a-tag v-if="item.sandboxEnabled" color="cyan">隔离沙箱</a-tag>
            <a-tag v-if="item.sandboxApprovalRequired" color="volcano">人工审批</a-tag>
            <a-tag v-if="item.longTermMemoryEnabled" color="geekblue">长期记忆</a-tag>
            <a-tag v-if="safeParseArray(item.toolCodesJson).length" color="blue">
              工具 ×{{ safeParseArray(item.toolCodesJson).length }}
            </a-tag>
            <a-tag v-if="safeParseArray(item.kbCodesJson).length" color="green">
              知识图谱 ×{{ safeParseArray(item.kbCodesJson).length }}
            </a-tag>
          </div>

          <!-- 底部操作栏 -->
          <div
            style="
              padding-top: 12px;
              border-top: 1px solid #f1f5f9;
              display: flex;
              justify-content: space-between;
              align-items: center;
              flex-wrap: wrap;
              gap: 8px;
            "
          >
            <a-space size="small">
              <a-button type="primary" size="small" @click="goPlayground(item.agentCode)">流式调试</a-button>
              <a-button size="small" @click="openApiDrawer(item)">OpenAPI</a-button>
            </a-space>

            <a-space size="small">
              <a-button size="small" type="text" @click="openEditor(item)">配置</a-button>
              <a-button size="small" type="text" @click="cloneAgent(item)">克隆</a-button>
              <a-button
                v-if="item.status !== 'PUBLISHED'"
                size="small"
                type="link"
                @click="togglePublish(item.agentCode, true)"
              >
                上线
              </a-button>
              <a-button v-else size="small" type="text" @click="togglePublish(item.agentCode, false)">
                下线
              </a-button>
              <a-popconfirm title="确定删除该智能体？" @confirm="deleteAgent(item.agentCode)">
                <a-button size="small" type="text" danger>删除</a-button>
              </a-popconfirm>
            </a-space>
          </div>
        </a-card>
      </a-col>
    </a-row>

    <!-- 智能体全量配置抽屉 -->
    <a-drawer v-model:open="drawerOpen" :title="editingTitle" width="660" @close="drawerOpen = false">
      <a-form layout="vertical">
        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="智能体唯一编码" required>
              <a-input v-model:value="form.agentCode" placeholder="如 finance-analyst" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="智能体展示名称" required>
              <a-input v-model:value="form.name" placeholder="如 财务报表沙箱分析助手" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="架构模式 (Agent Type)">
              <a-select v-model:value="form.agentType">
                <a-select-option value="REACT_AGENT">自主推理 Agent (LangGraph ReAct)</a-select-option>
                <a-select-option value="WORKFLOW_AGENT">工作流驱动 (绑定 DAG 工作流)</a-select-option>
                <a-select-option value="MULTI_AGENT">主从协同 (Supervisor + Sub-Agents)</a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="主大模型" required>
              <a-select v-model:value="form.modelCode">
                <a-select-option v-for="m in models" :key="m.modelCode" :value="m.modelCode">
                  {{ m.name }} ({{ m.modelCode }})
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="应用描述">
          <a-input v-model:value="form.description" />
        </a-form-item>

        <a-form-item v-if="form.agentType === 'WORKFLOW_AGENT'" label="绑定的可视化 DAG 工作流" required>
          <a-select v-model:value="form.workflowCode" placeholder="请选择工作流">
            <a-select-option v-for="w in workflows" :key="w.workflowCode" :value="w.workflowCode">
              {{ w.name }} ({{ w.workflowCode }})
            </a-select-option>
          </a-select>
        </a-form-item>

        <a-form-item label="系统提示词 (System Prompt)">
          <a-textarea v-model:value="form.systemPrompt" :rows="4" />
        </a-form-item>

        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="挂载 API / MCP 工具插件">
              <a-select v-model:value="selectedTools" mode="multiple" placeholder="可多选工具">
                <a-select-option v-for="t in tools" :key="t.toolCode" :value="t.toolCode">
                  [{{ t.toolType }}] {{ t.displayName }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="挂载技能规范包 (Skills)">
              <a-select v-model:value="selectedSkills" mode="multiple" placeholder="可多选技能">
                <a-select-option v-for="s in skills" :key="s.skillCode" :value="s.skillCode">
                  {{ s.name }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="关联知识库 (LightRAG 自动挂载检索工具)">
              <a-select
                v-model:value="selectedKbCodes"
                mode="tags"
                placeholder="选择已有知识库或输入新 kbCode"
              >
                <a-select-option v-for="code in availableKbCodes" :key="code" :value="code">
                  {{ code }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col v-if="form.agentType === 'MULTI_AGENT'" :span="12">
            <a-form-item label="委派子智能体 (Sub-Agents)">
              <a-select v-model:value="selectedSubAgents" mode="multiple">
                <a-select-option
                  v-for="ag in agents.filter((a) => a.agentCode !== form.agentCode)"
                  :key="ag.agentCode"
                  :value="ag.agentCode"
                >
                  {{ ag.name }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="开场欢迎语">
          <a-input v-model:value="form.welcomeMessage" />
        </a-form-item>

        <div style="background: #f8fafc; padding: 14px; border-radius: 8px; display: flex; gap: 24px; flex-wrap: wrap">
          <a-checkbox v-model:checked="form.sandboxEnabled">开启隔离代码/文件沙箱</a-checkbox>
          <a-checkbox v-model:checked="form.sandboxApprovalRequired">沙箱高危操作需人工审批</a-checkbox>
          <a-checkbox v-model:checked="form.longTermMemoryEnabled">开启外部长期记忆 (DB + Neo4j)</a-checkbox>
        </div>
      </a-form>

      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <a-button @click="drawerOpen = false">取消</a-button>
          <a-button type="primary" @click="saveAgent">保存智能体配置</a-button>
        </div>
      </template>
    </a-drawer>

    <!-- OpenAPI 对外开放网关抽屉 -->
    <a-drawer
      v-model:open="apiDrawerOpen"
      :title="`对外 OpenAPI 接入网关: ${activeApiAgent?.name || ''}`"
      width="680"
    >
      <template v-if="activeApiAgent">
        <a-alert
          v-if="activeApiAgent.status !== 'PUBLISHED'"
          type="warning"
          show-icon
          message="当前智能体尚未发布上线，外部调用将返回拒绝状态；请先点击「立即发布上线」"
          style="margin-bottom: 14px"
        >
          <template #action>
            <a-button size="small" type="primary" @click="publishAndRefreshApiAgent">立即发布上线</a-button>
          </template>
        </a-alert>

        <div
          style="
            background: #f8fafc;
            border: 1px solid #e2e8f0;
            border-radius: 10px;
            padding: 14px;
            margin-bottom: 16px;
          "
        >
          <div style="font-size: 12.5px; color: #475569; font-weight: 600; margin-bottom: 6px">
            对外开放端点（同步 JSON 与流式 SSE 双入口）
          </div>
          <div style="font-size: 12.5px; color: #0f172a; line-height: 1.7">
            <div>同步 JSON：<code>POST {{ currentOrigin }}/open-api/agents/{{ activeApiAgent.agentCode }}/chat</code></div>
            <div>流式 SSE：<code>POST {{ currentOrigin }}/open-api/agents/{{ activeApiAgent.agentCode }}/chat/stream</code></div>
          </div>

          <div style="font-size: 12.5px; color: #475569; font-weight: 600; margin: 14px 0 6px">
            专属鉴权密钥 (Authorization: Bearer &lt;API_KEY&gt; 或 X-Api-Key)
          </div>
          <div style="display: flex; gap: 8px; align-items: center">
            <a-input
              :value="activeApiAgent.apiKey || '尚未签发密钥，请点击右侧按钮生成'"
              readonly
              style="font-family: monospace"
            />
            <a-button v-if="activeApiAgent.apiKey" @click="copyText(activeApiAgent.apiKey, 'API Key 已复制')">
              复制密钥
            </a-button>
            <a-popconfirm
              title="生成/轮换密钥后旧密钥将立即失效，确认继续？"
              @confirm="rotateApiKey(activeApiAgent.agentCode)"
            >
              <a-button type="primary" ghost :loading="rotatingKey">
                {{ activeApiAgent.apiKey ? '轮换密钥' : '生成密钥' }}
              </a-button>
            </a-popconfirm>
          </div>
        </div>

        <!-- 多语言接入代码示例 -->
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px">
          <a-radio-group v-model:value="snippetLang" size="small" button-style="solid">
            <a-radio-button value="curl">cURL</a-radio-button>
            <a-radio-button value="python">Python (httpx)</a-radio-button>
            <a-radio-button value="ts">TypeScript (fetch)</a-radio-button>
          </a-radio-group>
          <a-button size="small" @click="copyText(currentCodeSnippet, '接入代码已复制')">复制代码</a-button>
        </div>

        <pre
          style="
            background: #0b1120;
            color: #e2e8f0;
            padding: 14px;
            border-radius: 10px;
            font-size: 12px;
            overflow-x: auto;
            margin-bottom: 18px;
          "
        >{{ currentCodeSnippet }}</pre>

        <!-- 在线真实网关测试 -->
        <div style="border-top: 1px solid #e2e8f0; padding-top: 16px">
          <div style="font-weight: 700; font-size: 14px; margin-bottom: 8px">在线网关鉴权与同步调用实测</div>
          <div style="display: flex; gap: 8px; margin-bottom: 12px">
            <a-input
              v-model:value="apiTestQuery"
              placeholder="输入测试问题，直接经 /open-api 鉴权网关调用..."
              @pressEnter="runOpenApiTest"
            />
            <a-button type="primary" :loading="testingOpenApi" @click="runOpenApiTest">发送测试请求</a-button>
          </div>

          <div
            v-if="apiTestResult"
            style="
              background: #f8fafc;
              border: 1px solid #cbd5e1;
              border-radius: 10px;
              padding: 12px;
              font-size: 12.5px;
            "
          >
            <div style="display: flex; justify-content: space-between; color: #64748b; margin-bottom: 6px">
              <span>RunId: <code>{{ apiTestResult.runId }}</code></span>
              <span>
                节点: <strong>{{ apiTestResult.engineNodeId }}</strong> · 耗时:
                <strong>{{ apiTestResult.durationMs }} ms</strong>
              </span>
            </div>
            <div style="white-space: pre-wrap; color: #0f172a">{{ apiTestResult.answer }}</div>
          </div>
        </div>
      </template>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { message } from 'ant-design-vue';
import {
  http,
  openApiHttp,
  type AgentAppItem,
  type KnowledgeDocItem,
  type LlmModelItem,
  type MultiResp,
  type OpenApiChatResult,
  type PageResult,
  type SingleResp,
  type SkillPackageItem,
  type ToolPluginItem,
  type WorkflowItem,
} from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

const store = usePlatformStore();
const router = useRouter();

const keyword = ref('');
const filterType = ref<string>('ALL');
const filterStatus = ref<string>('ALL');

const agents = ref<AgentAppItem[]>([]);
const models = ref<LlmModelItem[]>([]);
const tools = ref<ToolPluginItem[]>([]);
const skills = ref<SkillPackageItem[]>([]);
const workflows = ref<WorkflowItem[]>([]);

const drawerOpen = ref(false);
const editingTitle = ref('新建智能体');
const selectedTools = ref<string[]>([]);
const selectedSkills = ref<string[]>([]);
const selectedSubAgents = ref<string[]>([]);
const selectedKbCodes = ref<string[]>([]);
const availableKbCodes = ref<string[]>([]);

// OpenAPI 抽屉状态
const apiDrawerOpen = ref(false);
const activeApiAgent = ref<AgentAppItem | null>(null);
const rotatingKey = ref(false);
const snippetLang = ref<'curl' | 'python' | 'ts'>('curl');
const apiTestQuery = ref('请用一句话介绍你的核心能力');
const testingOpenApi = ref(false);
const apiTestResult = ref<OpenApiChatResult | null>(null);

const currentOrigin = typeof window !== 'undefined' ? window.location.origin : 'http://127.0.0.1:18080';

const typeFilterOptions = [
  { label: '全部应用', value: 'ALL' },
  { label: '自主 ReAct 智能体', value: 'REACT_AGENT' },
  { label: 'DAG 工作流驱动', value: 'WORKFLOW_AGENT' },
  { label: '主从 Multi-Agent', value: 'MULTI_AGENT' },
];

const form = reactive<AgentAppItem>({
  spaceId: 'default',
  agentCode: '',
  name: '',
  description: '',
  agentType: 'REACT_AGENT',
  status: 'PUBLISHED',
  modelCode: 'mock-local',
  systemPrompt: '你是一个严谨高效的企业级 AI 智能助手。',
  welcomeMessage: '你好！请问有什么可以帮你？',
  workflowCode: '',
  sandboxEnabled: true,
  sandboxApprovalRequired: false,
  longTermMemoryEnabled: true,
});

const filteredAgents = computed(() => {
  return agents.value.filter((item) => {
    const matchType = filterType.value === 'ALL' || item.agentType === filterType.value;
    const matchStatus = filterStatus.value === 'ALL' || item.status === filterStatus.value;
    return matchType && matchStatus;
  });
});

const currentCodeSnippet = computed(() => {
  const ag = activeApiAgent.value;
  if (!ag) return '';
  const url = `${currentOrigin}/open-api/agents/${ag.agentCode}/chat`;
  const key = ag.apiKey || 'lw-sk-YOUR_API_KEY';

  if (snippetLang.value === 'python') {
    return `import httpx

resp = httpx.post(
    "${url}",
    headers={"Authorization": "Bearer ${key}"},
    json={"query": "请分析当前架构要点", "sessionId": "ext_sess_01", "stream": False},
    timeout=120.0,
)
print(resp.json()["data"]["answer"])`;
  }
  if (snippetLang.value === 'ts') {
    return `const response = await fetch("${url}", {
  method: "POST",
  headers: {
    "Content-Type": "application/json",
    "Authorization": "Bearer ${key}",
  },
  body: JSON.stringify({ query: "请分析当前架构要点", stream: false }),
});
const result = await response.json();
console.log(result.data.answer);`;
  }
  return `curl -X POST "${url}" \\
  -H "Content-Type: application/json" \\
  -H "Authorization: Bearer ${key}" \\
  -d '{"query": "请分析当前架构要点", "sessionId": "ext_sess_01", "stream": false}'`;
});

function countByType(typeVal: string): number {
  if (typeVal === 'ALL') return agents.value.length;
  return agents.value.filter((a) => a.agentType === typeVal).length;
}

function agentBadgeGradient(type: string): string {
  if (type === 'WORKFLOW_AGENT') return 'linear-gradient(135deg, #059669, #10b981)';
  if (type === 'MULTI_AGENT') return 'linear-gradient(135deg, #7c3aed, #6366f1)';
  return 'linear-gradient(135deg, #2563eb, #06b6d4)';
}

function agentBadgeShort(type: string): string {
  if (type === 'WORKFLOW_AGENT') return 'DAG';
  if (type === 'MULTI_AGENT') return 'MAS';
  return 'ACT';
}

function agentTypeLabel(type: string): string {
  if (type === 'WORKFLOW_AGENT') return 'DAG 工作流';
  if (type === 'MULTI_AGENT') return '主从协同';
  return 'ReAct 智能体';
}

function safeParseArray(raw?: string): string[] {
  if (!raw) return [];
  try {
    const arr = JSON.parse(raw);
    return Array.isArray(arr) ? arr : [];
  } catch {
    return [];
  }
}

async function copyText(text: string, tip: string): Promise<void> {
  await navigator.clipboard.writeText(text);
  message.success(tip);
}

async function loadAgents(): Promise<void> {
  const res = await http.get<SingleResp<PageResult<AgentAppItem>>>('/agents', {
    params: { spaceId: store.currentSpaceId, keyword: keyword.value, pageSize: 100 },
  });
  agents.value = res.data.data?.content || [];
  if (activeApiAgent.value) {
    const refreshed = agents.value.find((a) => a.agentCode === activeApiAgent.value?.agentCode);
    if (refreshed) activeApiAgent.value = refreshed;
  }
}

async function loadResources(): Promise<void> {
  const [mRes, tRes, sRes, wRes, kRes] = await Promise.all([
    http.get<MultiResp<LlmModelItem>>('/models', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<ToolPluginItem>>('/tools', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<SkillPackageItem>>('/skills', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<WorkflowItem>>('/workflows', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<KnowledgeDocItem>>('/knowledge-docs', { params: { spaceId: store.currentSpaceId } }),
  ]);
  models.value = mRes.data.data || [];
  tools.value = tRes.data.data || [];
  skills.value = sRes.data.data || [];
  workflows.value = wRes.data.data || [];

  const kbSet = new Set<string>();
  for (const doc of kRes.data.data || []) {
    if (doc.kbCode) kbSet.add(doc.kbCode);
  }
  try {
    const wsRes = await http.get<SingleResp<{ lightRagWorkspaces: Array<{ kb_code: string }> }>>(
      '/runtimes/lightrag/workspaces',
      { params: { spaceId: store.currentSpaceId } },
    );
    for (const ws of wsRes.data.data?.lightRagWorkspaces || []) {
      if (ws.kb_code) kbSet.add(ws.kb_code);
    }
  } catch {
    // 引擎离线时保留管理库文档分组列表
  }
  availableKbCodes.value = Array.from(kbSet);
}

function openEditor(item?: AgentAppItem): void {
  if (item) {
    editingTitle.value = `编辑智能体: ${item.name}`;
    Object.assign(form, item);
    selectedTools.value = safeParseArray(item.toolCodesJson);
    selectedSkills.value = safeParseArray(item.skillCodesJson);
    selectedSubAgents.value = safeParseArray(item.subAgentCodesJson);
    selectedKbCodes.value = safeParseArray(item.kbCodesJson);
  } else {
    editingTitle.value = '新建智能体';
    Object.assign(form, {
      id: undefined,
      spaceId: store.currentSpaceId,
      agentCode: '',
      name: '',
      description: '',
      agentType: 'REACT_AGENT',
      status: 'PUBLISHED',
      modelCode: models.value[0]?.modelCode || 'mock-local',
      systemPrompt: '你是一个严谨高效的企业级 AI 智能助手。',
      welcomeMessage: '你好！请问有什么可以帮你？',
      workflowCode: '',
      sandboxEnabled: true,
      sandboxApprovalRequired: false,
      longTermMemoryEnabled: true,
    });
    selectedTools.value = [];
    selectedSkills.value = [];
    selectedSubAgents.value = [];
    selectedKbCodes.value = [];
  }
  drawerOpen.value = true;
}

async function cloneAgent(source: AgentAppItem): Promise<void> {
  const suffix = Math.floor(100 + Math.random() * 900);
  await http.post('/agents', {
    ...source,
    id: undefined,
    agentCode: `${source.agentCode}-copy-${suffix}`,
    name: `${source.name} (副本)`,
    status: 'DRAFT',
    apiKey: undefined,
  });
  message.success('已克隆为新草稿智能体');
  await loadAgents();
}

async function saveAgent(): Promise<void> {
  if (!form.agentCode || !form.name || !form.modelCode) {
    message.warning('请填写完整的智能体编码、名称与主模型');
    return;
  }
  await http.post('/agents', {
    ...form,
    spaceId: store.currentSpaceId,
    toolCodesJson: JSON.stringify(selectedTools.value),
    skillCodesJson: JSON.stringify(selectedSkills.value),
    subAgentCodesJson: JSON.stringify(selectedSubAgents.value),
    kbCodesJson: JSON.stringify(selectedKbCodes.value),
  });
  message.success('智能体配置已保存');
  drawerOpen.value = false;
  await loadAgents();
}

async function togglePublish(agentCode: string, online: boolean): Promise<void> {
  await http.post(online ? `/publish/agents/${agentCode}` : `/offline/agents/${agentCode}`);
  message.success(online ? '已发布上线并就绪 OpenAPI 密钥' : '已下线');
  await loadAgents();
}

async function deleteAgent(agentCode: string): Promise<void> {
  await http.delete(`/agents/${agentCode}`);
  message.success('已删除智能体');
  await loadAgents();
}

async function openApiDrawer(item: AgentAppItem): Promise<void> {
  activeApiAgent.value = item;
  apiTestResult.value = null;
  apiDrawerOpen.value = true;
  if (!item.apiKey) {
    await rotateApiKey(item.agentCode);
  }
}

async function publishAndRefreshApiAgent(): Promise<void> {
  if (!activeApiAgent.value) return;
  await togglePublish(activeApiAgent.value.agentCode, true);
}

async function rotateApiKey(agentCode: string): Promise<void> {
  rotatingKey.value = true;
  try {
    const res = await http.post<SingleResp<AgentAppItem>>(`/agents/${agentCode}/api-key`);
    if (res.data.data) {
      activeApiAgent.value = res.data.data;
    }
    message.success('OpenAPI 密钥已签发更新');
    await loadAgents();
  } finally {
    rotatingKey.value = false;
  }
}

async function runOpenApiTest(): Promise<void> {
  const ag = activeApiAgent.value;
  if (!ag || !ag.apiKey) {
    message.warning('请先生成 API 密钥');
    return;
  }
  if (!apiTestQuery.value.trim()) {
    message.warning('请输入测试提问');
    return;
  }
  testingOpenApi.value = true;
  try {
    const res = await openApiHttp.post<SingleResp<OpenApiChatResult>>(
      `/agents/${ag.agentCode}/chat`,
      { query: apiTestQuery.value.trim(), stream: false },
      { headers: { Authorization: `Bearer ${ag.apiKey}` } },
    );
    apiTestResult.value = res.data.data;
    message.success('OpenAPI 网关调用成功');
  } catch (err: any) {
    const detail = err?.response?.data?.message || err?.message || 'OpenAPI 调用失败';
    message.error(detail);
  } finally {
    testingOpenApi.value = false;
  }
}

function goPlayground(agentCode: string): void {
  router.push(`/playground/${agentCode}`);
}

watch(() => store.currentSpaceId, async () => {
  await Promise.all([loadAgents(), loadResources()]);
});

onMounted(async () => {
  await Promise.all([loadAgents(), loadResources()]);
});
</script>
