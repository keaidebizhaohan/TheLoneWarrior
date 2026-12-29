<template>
  <div class="page-card">
    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 18px">
      <div>
        <h2 style="margin: 0; font-size: 19px">工具与 MCP 插件中心 (Plugin &amp; Tool Hub)</h2>
        <div style="color: #64748b; font-size: 13px; margin-top: 4px">
          兼容复杂嵌套 JSON Schema 入参校验、Path/Query/Header/Body 参数引用映射、沙箱归档路径自动换算以及远程 MCP Server 挂载
        </div>
      </div>
      <a-space>
        <a-button @click="createNestedDemoTool">导入复杂嵌套 API 示例</a-button>
        <a-button type="primary" @click="openEditor()">+ 新建工具 / MCP</a-button>
      </a-space>
    </div>

    <a-row :gutter="[16, 16]">
      <a-col v-for="tool in tools" :key="tool.toolCode" :xs="24" :md="12" :lg="8">
        <a-card hoverable style="border-radius: 10px; height: 100%">
          <template #title>
            <div style="display: flex; align-items: center; justify-content: space-between">
              <span>{{ tool.displayName || tool.name }}</span>
              <a-tag :color="tool.toolType === 'MCP' ? 'purple' : 'blue'">{{ tool.toolType }}</a-tag>
            </div>
          </template>
          <div style="font-size: 12px; color: #64748b; margin-bottom: 8px">
            编码: <code>{{ tool.toolCode }}</code> | 调用名: <code>{{ tool.name }}</code>
          </div>
          <p style="font-size: 13px; color: #334155; min-height: 38px">{{ tool.description }}</p>
          <div style="font-size: 12px; color: #475569; margin-bottom: 12px; word-break: break-all">
            <a-tag v-if="tool.toolType === 'API'" color="geekblue">{{ tool.requestMethod || 'POST' }}</a-tag>
            <span>{{ tool.endpointUrl }}</span>
          </div>
          <div style="display: flex; gap: 6px; margin-bottom: 12px">
            <a-tag v-if="tool.requireApproval" color="volcano">高危需人工审批</a-tag>
            <a-tag :color="tool.published !== false ? 'green' : 'default'">
              {{ tool.published !== false ? '已发布' : '草稿' }}
            </a-tag>
          </div>
          <div style="display: flex; justify-content: space-between">
            <a-button v-if="tool.toolType === 'API'" type="primary" ghost size="small" @click="openDebugger(tool)">
              在线单步调试
            </a-button>
            <span v-else />
            <a-space>
              <a-button size="small" @click="openEditor(tool)">配置</a-button>
              <a-popconfirm title="确认删除该工具插件？" @confirm="removeTool(tool.toolCode)">
                <a-button size="small" danger>删除</a-button>
              </a-popconfirm>
            </a-space>
          </div>
        </a-card>
      </a-col>
    </a-row>

    <a-drawer v-model:open="drawerOpen" :title="isEdit ? '编辑工具 / MCP 插件' : '注册工具 / MCP 插件'" width="700">
      <a-form layout="vertical">
        <a-row :gutter="12">
          <a-col :span="8">
            <a-form-item label="插件类型" required>
              <a-select v-model:value="form.toolType">
                <a-select-option value="API">HTTP API 工具 (支持参数映射)</a-select-option>
                <a-select-option value="MCP">远程 MCP Server (JSON-RPC)</a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="工具唯一编码 (toolCode)" required>
              <a-input v-model:value="form.toolCode" :disabled="isEdit" placeholder="如 order-query-api" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item label="模型函数标识 (snake_case)" required>
              <a-input v-model:value="form.name" placeholder="如 query_customer_orders" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="中文展示名称" required>
              <a-input v-model:value="form.displayName" placeholder="如 客户订单综合查询" />
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="HTTP 方法" v-if="form.toolType === 'API'">
              <a-select v-model:value="form.requestMethod">
                <a-select-option value="POST">POST</a-select-option>
                <a-select-option value="GET">GET</a-select-option>
                <a-select-option value="PUT">PUT</a-select-option>
                <a-select-option value="DELETE">DELETE</a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="6">
            <a-form-item label="触发人工审批">
              <a-switch v-model:checked="form.requireApproval" checked-children="需审批" un-checked-children="免审" />
            </a-form-item>
          </a-col>
        </a-row>

        <a-form-item label="工具功能描述 (供大模型理解何时调用)" required>
          <a-textarea v-model:value="form.description" :rows="2" />
        </a-form-item>

        <a-form-item :label="form.toolType === 'MCP' ? 'MCP Server Endpoint URL' : 'API URL (支持 {tenantId} 路径占位符)'" required>
          <a-input v-model:value="form.endpointUrl" placeholder="http://127.0.0.1:8001/api/v1/health" />
        </a-form-item>

        <template v-if="form.toolType === 'API'">
          <a-divider orientation="left" style="font-size: 13px">参数位置映射表 (Header / Path / Query / Body)</a-divider>
          <div
            v-for="(mp, idx) in paramMappings"
            :key="idx"
            style="display: flex; gap: 8px; margin-bottom: 8px; align-items: center"
          >
            <a-input v-model:value="mp.param_name" placeholder="目标参数名 (如 tenantId)" style="width: 170px" />
            <a-select v-model:value="mp.param_position" style="width: 115px">
              <a-select-option value="path">Path</a-select-option>
              <a-select-option value="query">Query</a-select-option>
              <a-select-option value="header">Header</a-select-option>
              <a-select-option value="body">Body</a-select-option>
            </a-select>
            <a-select v-model:value="mp.assign_method" style="width: 130px">
              <a-select-option value="quote">引用模型入参</a-select-option>
              <a-select-option value="fixed">固定常量值</a-select-option>
            </a-select>
            <a-input v-model:value="mp.param_value" placeholder="入参路径或固定值" style="flex: 1" />
            <a-button size="small" danger @click="paramMappings.splice(idx, 1)">移除</a-button>
          </div>
          <a-button size="small" type="dashed" block style="margin-bottom: 16px" @click="addMappingRow">
            + 添加参数映射规则
          </a-button>

          <a-form-item label="入参 JSON Schema (inputSchemaJson)">
            <a-textarea v-model:value="form.inputSchemaJson" :rows="7" style="font-family: monospace; font-size: 12px" />
          </a-form-item>

          <a-divider orientation="left" style="font-size: 13px">接口鉴权配置 (与引擎 PluginAuthConfig 对齐)</a-divider>
          <a-row :gutter="10" align="middle">
            <a-col :span="4">
              <a-form-item label="启用鉴权">
                <a-switch v-model:checked="authForm.enabled" />
              </a-form-item>
            </a-col>
            <a-col :span="6">
              <a-form-item label="鉴权方式">
                <a-select v-model:value="authForm.auth_type" :disabled="!authForm.enabled">
                  <a-select-option value="NONE">NONE</a-select-option>
                  <a-select-option value="BEARER">BEARER</a-select-option>
                  <a-select-option value="API_KEY">API_KEY</a-select-option>
                  <a-select-option value="CUSTOM_HEADER">CUSTOM_HEADER</a-select-option>
                </a-select>
              </a-form-item>
            </a-col>
            <a-col :span="6">
              <a-form-item label="Header 名称">
                <a-input
                  v-model:value="authForm.header_name"
                  :disabled="!authForm.enabled || authForm.auth_type === 'BEARER'"
                  placeholder="Authorization / X-API-Key"
                />
              </a-form-item>
            </a-col>
            <a-col :span="8">
              <a-form-item label="密钥值 (secret_value)">
                <a-input-password
                  v-model:value="authForm.secret_value"
                  :disabled="!authForm.enabled || authForm.auth_type === 'NONE'"
                  placeholder="填写 Token 或 API Key"
                />
              </a-form-item>
            </a-col>
          </a-row>
        </template>

        <div style="display: flex; justify-content: flex-end; gap: 10px; margin-top: 16px">
          <a-button @click="drawerOpen = false">取消</a-button>
          <a-button type="primary" @click="saveTool">保存插件配置</a-button>
        </div>
      </a-form>
    </a-drawer>

    <a-modal
      v-model:open="debugModalOpen"
      :title="`在线单步调试工具: ${debuggingTool?.displayName || debuggingTool?.name || ''}`"
      width="640px"
      okText="发送至无状态引擎执行"
      :confirmLoading="debugLoading"
      @ok="runToolDebug"
    >
      <div style="margin-bottom: 10px; font-size: 12px; color: #64748b">
        请求将经由 Java 管理端封装无状态工具契约，转发至底层 Python 引擎 <code>/api/v1/tools/debug</code> 真实执行。
      </div>
      <a-form layout="vertical">
        <a-form-item label="测试入参 JSON (Arguments)">
          <a-textarea v-model:value="debugArgsJson" :rows="6" style="font-family: monospace; font-size: 12px" />
        </a-form-item>
        <a-form-item v-if="debugOutput" label="引擎执行返回结果">
          <pre
            style="
              background: #0f172a;
              color: #e2e8f0;
              padding: 12px;
              border-radius: 8px;
              max-height: 240px;
              overflow: auto;
              font-size: 12px;
            "
          >{{ debugOutput }}</pre>
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue';
import { message } from 'ant-design-vue';
import { http, type MultiResp, type SingleResp, type ToolPluginItem } from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

interface ParamMappingRow {
  param_name: string;
  param_position: 'path' | 'query' | 'header' | 'body';
  assign_method: 'quote' | 'fixed';
  param_value: string;
}

interface AuthConfigForm {
  enabled: boolean;
  auth_type: 'NONE' | 'BEARER' | 'API_KEY' | 'CUSTOM_HEADER';
  header_name: string;
  secret_value: string;
}

const store = usePlatformStore();
const tools = ref<ToolPluginItem[]>([]);
const drawerOpen = ref(false);
const isEdit = ref(false);
const paramMappings = ref<ParamMappingRow[]>([]);
const authForm = reactive<AuthConfigForm>({
  enabled: false,
  auth_type: 'BEARER',
  header_name: 'Authorization',
  secret_value: '',
});

const debugModalOpen = ref(false);
const debugLoading = ref(false);
const debuggingTool = ref<ToolPluginItem | null>(null);
const debugArgsJson = ref('{\n  "tenantId": "t_001",\n  "page": 1\n}');
const debugOutput = ref('');

const form = reactive<ToolPluginItem>({
  spaceId: 'default',
  toolCode: '',
  name: '',
  displayName: '',
  toolType: 'API',
  description: '',
  endpointUrl: '',
  requestMethod: 'POST',
  inputSchemaJson: '{\n  "type": "object",\n  "properties": {}\n}',
  paramMappingsJson: '[]',
  authConfigJson: '{\n  "enabled": false,\n  "auth_type": "BEARER",\n  "header_name": "Authorization",\n  "secret_value": ""\n}',
  requireApproval: false,
  published: true,
});

async function loadTools(): Promise<void> {
  const res = await http.get<MultiResp<ToolPluginItem>>('/tools', {
    params: { spaceId: store.currentSpaceId },
  });
  tools.value = res.data.data || [];
}

function addMappingRow(): void {
  paramMappings.value.push({
    param_name: '',
    param_position: 'query',
    assign_method: 'quote',
    param_value: '',
  });
}

function openEditor(item?: ToolPluginItem): void {
  if (item) {
    isEdit.value = true;
    Object.assign(form, item);
    try {
      paramMappings.value = JSON.parse(item.paramMappingsJson || '[]');
    } catch {
      paramMappings.value = [];
    }
    try {
      const parsedAuth = JSON.parse(item.authConfigJson || '{}');
      authForm.enabled = Boolean(parsedAuth.enabled);
      authForm.auth_type = parsedAuth.auth_type || 'BEARER';
      authForm.header_name = parsedAuth.header_name || 'Authorization';
      authForm.secret_value = parsedAuth.secret_value || '';
    } catch {
      Object.assign(authForm, { enabled: false, auth_type: 'BEARER', header_name: 'Authorization', secret_value: '' });
    }
  } else {
    isEdit.value = false;
    Object.assign(form, {
      id: undefined,
      spaceId: store.currentSpaceId,
      toolCode: '',
      name: '',
      displayName: '',
      toolType: 'API',
      description: '',
      endpointUrl: 'http://127.0.0.1:8001/api/v1/health',
      requestMethod: 'GET',
      inputSchemaJson: '{\n  "type": "object",\n  "properties": {\n    "trace": { "type": "string" }\n  }\n}',
      paramMappingsJson: '[]',
      authConfigJson: '{\n  "enabled": false,\n  "auth_type": "BEARER",\n  "header_name": "Authorization",\n  "secret_value": ""\n}',
      requireApproval: false,
      published: true,
    });
    paramMappings.value = [];
    Object.assign(authForm, { enabled: false, auth_type: 'BEARER', header_name: 'Authorization', secret_value: '' });
  }
  drawerOpen.value = true;
}

function createNestedDemoTool(): void {
  openEditor();
  form.toolCode = 'nested-order-gateway';
  form.name = 'nested_order_gateway';
  form.displayName = '复杂嵌套参数映射示例工具';
  form.requestMethod = 'GET';
  form.endpointUrl = 'http://127.0.0.1:8001/api/v1/health';
  form.description = '演示 Path / Query / Header / Body 多位置参数引用映射与在线调试连通性';
  form.inputSchemaJson = JSON.stringify(
    {
      type: 'object',
      properties: {
        traceEnabled: { type: 'string', description: '链路追踪开关' },
        channel: { type: 'string', description: '调用渠道标识' },
      },
    },
    null,
    2,
  );
  paramMappings.value = [
    { param_name: 'X-Trace-Enabled', param_position: 'header', assign_method: 'quote', param_value: 'traceEnabled' },
    { param_name: 'channel', param_position: 'query', assign_method: 'quote', param_value: 'channel' },
  ];
}

async function saveTool(): Promise<void> {
  if (!form.toolCode || !form.name || !form.endpointUrl) {
    message.warning('请填写完整的工具编码、调用函数名和 URL');
    return;
  }
  form.spaceId = store.currentSpaceId;
  form.paramMappingsJson = JSON.stringify(paramMappings.value);
  form.authConfigJson = JSON.stringify({
    enabled: authForm.enabled,
    auth_type: authForm.auth_type,
    header_name: authForm.header_name || 'Authorization',
    secret_value: authForm.secret_value || '',
  });
  await http.post('/tools', form);
  message.success('工具插件已保存');
  drawerOpen.value = false;
  await loadTools();
}

async function removeTool(toolCode: string): Promise<void> {
  await http.delete(`/tools/${toolCode}`);
  message.success('已删除该插件');
  await loadTools();
}

function openDebugger(tool: ToolPluginItem): void {
  debuggingTool.value = tool;
  debugOutput.value = '';
  debugArgsJson.value = '{\n  "traceEnabled": "true",\n  "channel": "adp-console"\n}';
  debugModalOpen.value = true;
}

async function runToolDebug(): Promise<void> {
  if (!debuggingTool.value) return;
  let parsedInputs: Record<string, unknown> = {};
  try {
    parsedInputs = JSON.parse(debugArgsJson.value || '{}');
  } catch {
    message.error('测试入参不是合法的 JSON 格式');
    return;
  }
  debugLoading.value = true;
  try {
    const res = await http.post<SingleResp<{ debugResult: string }>>('/runtimes/tools/debug', {
      sessionId: 'tool_debug_probe',
      toolCode: debuggingTool.value.toolCode,
      inputs: parsedInputs,
    });
    debugOutput.value = res.data.data?.debugResult || '无输出';
  } catch (err: any) {
    debugOutput.value = `调用异常: ${err?.response?.data?.errMessage || err?.message || String(err)}`;
  } finally {
    debugLoading.value = false;
  }
}

watch(() => store.currentSpaceId, loadTools);
onMounted(loadTools);
</script>
