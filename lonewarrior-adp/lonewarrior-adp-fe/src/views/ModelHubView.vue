<template>
  <div class="page-card">
    <div style="display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 18px">
      <div>
        <h2 style="margin: 0; font-size: 19px; font-weight: 700">大模型注册与测活中心 (Model Hub)</h2>
        <div style="color: #64748b; font-size: 13px; margin-top: 4px">
          统一托管 OpenAI 兼容协议模型（Gemini / Qwen / DeepSeek / OpenAI / Ollama / vLLM）；凭证由管理平台保存并在运行态按请求无状态下发
        </div>
      </div>
      <a-space wrap>
        <a-button :loading="pingingAll" @click="pingAllModels">⚡ 一键全部测活</a-button>
        <a-dropdown>
          <a-button>快速填入预设模板</a-button>
          <template #overlay>
            <a-menu @click="onPresetClick">
              <a-menu-item key="gemini">Google Gemini 3 Flash (OpenAI 兼容)</a-menu-item>
              <a-menu-item key="qwen">通义千问 DashScope (qwen-plus)</a-menu-item>
              <a-menu-item key="deepseek">DeepSeek 推理模型 (deepseek-reasoner)</a-menu-item>
              <a-menu-item key="ollama">本地 Ollama 服务 (qwen2.5:14b)</a-menu-item>
              <a-menu-item key="mock">内置免 Key 离线联调驱动 (mock://local)</a-menu-item>
            </a-menu>
          </template>
        </a-dropdown>
        <a-button type="primary" @click="openModal()">+ 注册大模型</a-button>
      </a-space>
    </div>

    <a-table :dataSource="models" :columns="columns" rowKey="modelCode" :loading="loading" :pagination="{ pageSize: 10 }">
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'provider'">
          <a-tag color="blue">{{ record.provider }}</a-tag>
          <a-tag color="purple">{{ record.modelType || 'CHAT' }}</a-tag>
        </template>
        <template v-else-if="column.key === 'endpoint'">
          <code style="font-size: 12px; color: #334155">{{ record.baseUrl }}</code>
        </template>
        <template v-else-if="column.key === 'quota'">
          <span style="font-size: 12px; color: #475569">
            Ctx: {{ record.contextLength || 32768 }} / Out: {{ record.maxTokens || 4096 }}
          </span>
        </template>
        <template v-else-if="column.key === 'ping'">
          <template v-if="pingMap[record.modelCode]">
            <a-tooltip
              :title="
                pingMap[record.modelCode].reachable
                  ? `节点 ${pingMap[record.modelCode].node_id} 响应: ${pingMap[record.modelCode].reply_preview}`
                  : pingMap[record.modelCode].error
              "
            >
              <a-tag v-if="pingMap[record.modelCode].reachable" color="success">
                ✔ 连通 {{ pingMap[record.modelCode].latency_ms }} ms
              </a-tag>
              <a-tag v-else color="error">✖ 不可达</a-tag>
            </a-tooltip>
          </template>
          <span v-else style="font-size: 12px; color: #94a3b8">未检测</span>
        </template>
        <template v-else-if="column.key === 'enabled'">
          <a-badge
            :status="record.enabled !== false ? 'success' : 'default'"
            :text="record.enabled !== false ? '已启用' : '已停用'"
          />
        </template>
        <template v-else-if="column.key === 'actions'">
          <a-space size="small">
            <a-button
              size="small"
              type="primary"
              ghost
              :loading="Boolean(pingLoadingMap[record.modelCode])"
              @click="pingSingleModel(record.modelCode)"
            >
              测活
            </a-button>
            <a-button size="small" @click="openModal(record)">编辑</a-button>
            <a-popconfirm title="确认移除该模型配置？" @confirm="removeModel(record.modelCode)">
              <a-button size="small" danger>删除</a-button>
            </a-popconfirm>
          </a-space>
        </template>
      </template>
    </a-table>

    <a-modal v-model:open="modalOpen" :title="isEdit ? '编辑大模型配置' : '注册大模型配置'" width="620px" @ok="saveModel">
      <a-form layout="vertical">
        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="模型唯一编码 (modelCode)" required>
              <a-input v-model:value="form.modelCode" :disabled="isEdit" placeholder="例如 gemini-3-flash" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="展示名称" required>
              <a-input v-model:value="form.name" placeholder="例如 Google Gemini 3 Flash" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="12">
          <a-col :span="8">
            <a-form-item label="供应商 (Provider)" required>
              <a-select v-model:value="form.provider">
                <a-select-option value="GEMINI">GEMINI (Google AI)</a-select-option>
                <a-select-option value="QWEN">QWEN (阿里百炼)</a-select-option>
                <a-select-option value="DEEPSEEK">DEEPSEEK</a-select-option>
                <a-select-option value="OPENAI">OPENAI</a-select-option>
                <a-select-option value="OLLAMA">OLLAMA (本地)</a-select-option>
                <a-select-option value="VLLM">VLLM (私有化)</a-select-option>
                <a-select-option value="MOCK">MOCK (离线联调)</a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="调用模型名 (modelName)" required>
              <a-input v-model:value="form.modelName" placeholder="如 gemini-3-flash-preview" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="模型类别">
              <a-select v-model:value="form.modelType">
                <a-select-option value="CHAT">对话推理 (CHAT)</a-select-option>
                <a-select-option value="REASONING">深度思考 (REASONING)</a-select-option>
                <a-select-option value="EMBEDDING">向量表征 (EMBEDDING)</a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="API Base URL (OpenAI 兼容地址，离线测试填 mock://local)" required>
          <a-input v-model:value="form.baseUrl" placeholder="https://generativelanguage.googleapis.com/v1beta/openai" />
        </a-form-item>

        <a-form-item label="API Key (MOCK 或内网免鉴权可留空)">
          <a-input-password v-model:value="form.apiKey" placeholder="sk-..." />
        </a-form-item>

        <a-row :gutter="12">
          <a-col :span="10">
            <a-form-item label="上下文窗口 (Context Length)">
              <a-input-number v-model:value="form.contextLength" :min="1024" :step="1024" style="width: 100%" />
            </a-form-item>
          </a-col>
          <a-col :span="10">
            <a-form-item label="最大输出 Token (Max Tokens)">
              <a-input-number v-model:value="form.maxTokens" :min="256" :step="512" style="width: 100%" />
            </a-form-item>
          </a-col>
          <a-col :span="4">
            <a-form-item label="启用状态">
              <a-switch v-model:checked="form.enabled" />
            </a-form-item>
          </a-col>
        </a-row>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue';
import { message } from 'ant-design-vue';
import { http, type LlmModelItem, type ModelPingResult, type MultiResp, type SingleResp } from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

const store = usePlatformStore();
const loading = ref(false);
const models = ref<LlmModelItem[]>([]);
const modalOpen = ref(false);
const isEdit = ref(false);

const pingMap = reactive<Record<string, ModelPingResult>>({});
const pingLoadingMap = reactive<Record<string, boolean>>({});
const pingingAll = ref(false);

const columns = [
  { title: '模型编码', dataIndex: 'modelCode', key: 'modelCode', width: 145 },
  { title: '模型名称', dataIndex: 'name', key: 'name', width: 175 },
  { title: '供应商 / 类型', key: 'provider', width: 165 },
  { title: '远端调用标识', dataIndex: 'modelName', key: 'modelName', width: 160 },
  { title: 'Base URL', key: 'endpoint', ellipsis: true },
  { title: 'Token 规格', key: 'quota', width: 165 },
  { title: '连通延迟', key: 'ping', width: 135 },
  { title: '状态', key: 'enabled', width: 85 },
  { title: '操作', key: 'actions', width: 185 },
];

const form = reactive<LlmModelItem>({
  spaceId: 'default',
  modelCode: '',
  name: '',
  provider: 'QWEN',
  modelName: 'qwen-plus',
  modelType: 'CHAT',
  baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
  apiKey: '',
  contextLength: 32768,
  maxTokens: 4096,
  enabled: true,
});

async function loadModels(): Promise<void> {
  loading.value = true;
  try {
    const res = await http.get<MultiResp<LlmModelItem>>('/models', {
      params: { spaceId: store.currentSpaceId },
    });
    models.value = res.data.data || [];
  } finally {
    loading.value = false;
  }
}

async function pingSingleModel(modelCode: string): Promise<void> {
  pingLoadingMap[modelCode] = true;
  try {
    const res = await http.post<SingleResp<{ modelPingResult: ModelPingResult }>>(
      `/runtimes/models/${modelCode}/ping`,
    );
    const pingRes = res.data.data?.modelPingResult;
    if (pingRes) {
      pingMap[modelCode] = pingRes;
      if (pingRes.reachable) {
        message.success(`[${modelCode}] 连通正常 (${pingRes.latency_ms} ms)`);
      } else {
        message.warning(`[${modelCode}] 测活不可达: ${pingRes.error || '连接失败'}`);
      }
    }
  } finally {
    pingLoadingMap[modelCode] = false;
  }
}

async function pingAllModels(): Promise<void> {
  pingingAll.value = true;
  try {
    await Promise.all(models.value.map((m) => pingSingleModel(m.modelCode)));
  } finally {
    pingingAll.value = false;
  }
}

function openModal(record?: LlmModelItem): void {
  if (record) {
    isEdit.value = true;
    Object.assign(form, record);
  } else {
    isEdit.value = false;
    Object.assign(form, {
      id: undefined,
      spaceId: store.currentSpaceId,
      modelCode: '',
      name: '',
      provider: 'QWEN',
      modelName: 'qwen-plus',
      modelType: 'CHAT',
      baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
      apiKey: '',
      contextLength: 32768,
      maxTokens: 4096,
      enabled: true,
    });
  }
  modalOpen.value = true;
}

function onPresetClick(info: { key: string | number }): void {
  openModal();
  const key = String(info.key);
  if (key === 'gemini') {
    Object.assign(form, {
      modelCode: 'gemini-3-flash',
      name: 'Google Gemini 3 Flash',
      provider: 'GEMINI',
      modelName: 'gemini-3-flash-preview',
      modelType: 'REASONING',
      baseUrl: 'https://generativelanguage.googleapis.com/v1beta/openai',
      contextLength: 1048576,
      maxTokens: 8192,
    });
  } else if (key === 'mock') {
    Object.assign(form, {
      modelCode: 'mock-local',
      name: '内置离线联调大模型',
      provider: 'MOCK',
      modelName: 'mock-chat',
      modelType: 'REASONING',
      baseUrl: 'mock://local',
      apiKey: '',
    });
  } else if (key === 'qwen') {
    Object.assign(form, {
      modelCode: 'qwen-plus',
      name: '通义千问 Plus',
      provider: 'QWEN',
      modelName: 'qwen-plus',
      modelType: 'CHAT',
      baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    });
  } else if (key === 'deepseek') {
    Object.assign(form, {
      modelCode: 'deepseek-r1',
      name: 'DeepSeek R1 深度推理',
      provider: 'DEEPSEEK',
      modelName: 'deepseek-reasoner',
      modelType: 'REASONING',
      baseUrl: 'https://api.deepseek.com/v1',
    });
  } else if (key === 'ollama') {
    Object.assign(form, {
      modelCode: 'ollama-qwen25',
      name: '本地 Ollama Qwen2.5',
      provider: 'OLLAMA',
      modelName: 'qwen2.5:14b',
      modelType: 'CHAT',
      baseUrl: 'http://127.0.0.1:11434/v1',
    });
  }
}

async function saveModel(): Promise<void> {
  if (!form.modelCode || !form.name || !form.baseUrl) {
    message.warning('请填写完整的模型编码、名称和 Base URL');
    return;
  }
  form.spaceId = store.currentSpaceId;
  await http.post('/models', form);
  message.success('大模型配置已保存');
  modalOpen.value = false;
  await loadModels();
}

async function removeModel(modelCode: string): Promise<void> {
  await http.delete(`/models/${modelCode}`);
  message.success('已删除模型');
  await loadModels();
}

watch(() => store.currentSpaceId, loadModels);
onMounted(loadModels);
</script>
