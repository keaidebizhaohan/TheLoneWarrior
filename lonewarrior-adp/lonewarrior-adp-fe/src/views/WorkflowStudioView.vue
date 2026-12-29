<template>
  <div class="page-card" style="padding: 18px">
    <div style="display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 14px">
      <div>
        <h2 style="margin: 0; font-size: 19px; font-weight: 700">
          可视化 DAG 工作流编排工作室 (LangGraph Workflow Studio)
        </h2>
        <div style="color: #64748b; font-size: 13px; margin-top: 2px">
          内置可视化画布动态编译为无状态 LangGraph <code>StateGraph</code>；支持自动拓扑排版、画布缩放、JSON 导入导出与单节点快照
        </div>
      </div>
      <a-space wrap>
        <a-select
          v-model:value="activeWorkflowCode"
          placeholder="切换已有工作流"
          style="width: 220px"
          @change="onSelectWorkflow"
        >
          <a-select-option v-for="wf in workflows" :key="wf.workflowCode" :value="wf.workflowCode">
            {{ wf.name }} ({{ wf.workflowCode }})
          </a-select-option>
        </a-select>
        <a-button @click="loadEnterpriseTemplate">企业模板</a-button>
        <a-button @click="createBlankWorkflow">+ 空白流</a-button>
        <a-button @click="exportWorkflowJson">导出 JSON</a-button>
        <a-button @click="importModalOpen = true">导入 JSON</a-button>
        <a-button type="primary" @click="saveCurrentWorkflow">保存 DAG</a-button>
        <a-button
          v-if="!running"
          type="primary"
          style="background: #059669; border-color: #059669"
          @click="runWorkflowStream"
        >
          ▶ 流式试运行
        </a-button>
        <a-button v-else danger @click="stopWorkflowRun">■ 跨节点停止</a-button>
      </a-space>
    </div>

    <a-row :gutter="14">
      <a-col :xs="24" :lg="16">
        <div
          style="
            background: #f8fafc;
            border: 1px solid #dbe3f0;
            border-radius: 12px;
            padding: 10px;
            margin-bottom: 12px;
          "
        >
          <!-- 画布工具栏：节点添加 + 自动拓扑布局 + 缩放 -->
          <div style="display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 8px">
            <a-space wrap size="small">
              <span style="font-size: 12px; color: #475569; font-weight: 600">节点库：</span>
              <a-button size="small" @click="addNode('llm', 'LLM 推理')">+ LLM</a-button>
              <a-button size="small" @click="addNode('knowledge', 'LightRAG 检索')">+ LightRAG</a-button>
              <a-button size="small" @click="addNode('code_sandbox', 'Python 沙箱')">+ 沙箱代码</a-button>
              <a-button size="small" @click="addNode('tool', 'API 工具')">+ API 工具</a-button>
              <a-button size="small" @click="addNode('condition', '条件路由')">+ 条件分支</a-button>
              <a-button size="small" @click="addNode('end', '汇总结束')">+ End</a-button>
            </a-space>

            <a-space size="small">
              <a-button size="small" type="primary" ghost @click="autoTopologicalLayout">✨ 自动拓扑排版</a-button>
              <a-button-group size="small">
                <a-button @click="adjustZoom(-0.1)">-</a-button>
                <a-button @click="zoomScale = 1">{{ Math.round(zoomScale * 100) }}%</a-button>
                <a-button @click="adjustZoom(0.1)">+</a-button>
              </a-button-group>
            </a-space>
          </div>

          <div v-if="linkingSourceId" style="font-size: 12px; color: #2563eb; margin-bottom: 6px">
            正在从 <a-tag color="processing">{{ linkingSourceId }}</a-tag> 建立有向连线，请点击目标节点...
            <a-button type="link" size="small" @click="linkingSourceId = null">取消连线</a-button>
          </div>

          <div
            ref="canvasRef"
            style="
              position: relative;
              height: 440px;
              background-color: #ffffff;
              background-image: radial-gradient(#cbd5e1 1px, transparent 1px);
              background-size: 18px 18px;
              border: 1px solid #e2e8f0;
              border-radius: 10px;
              overflow: auto;
              user-select: none;
            "
            @mousemove="onCanvasMouseMove"
            @mouseup="onCanvasMouseUp"
            @mouseleave="onCanvasMouseUp"
          >
            <div
              :style="{
                position: 'relative',
                width: '1500px',
                height: '820px',
                transform: `scale(${zoomScale})`,
                transformOrigin: '0 0',
              }"
            >
              <svg style="position: absolute; inset: 0; width: 1500px; height: 820px; pointer-events: none">
                <defs>
                  <marker id="dag-arrow" markerWidth="10" markerHeight="8" refX="9" refY="4" orient="auto">
                    <polygon points="0 0, 10 4, 0 8" fill="#64748b" />
                  </marker>
                </defs>
                <g v-for="(edge, idx) in edges" :key="`${edge.source_node_id}->${edge.target_node_id}_${idx}`">
                  <path
                    :d="computeEdgePath(edge.source_node_id, edge.target_node_id)"
                    fill="none"
                    :stroke="finishedNodeIds.includes(edge.source_node_id) ? '#10b981' : '#94a3b8'"
                    stroke-width="2.2"
                    marker-end="url(#dag-arrow)"
                  />
                </g>
              </svg>

              <div
                v-for="node in nodes"
                :key="node.node_id"
                :class="{ 'node-pulse': activeRunningNodeId === node.node_id }"
                :style="{
                  position: 'absolute',
                  left: `${nodePos[node.node_id]?.x ?? 40}px`,
                  top: `${nodePos[node.node_id]?.y ?? 40}px`,
                  width: '192px',
                  background: selectedNodeId === node.node_id ? '#eff6ff' : '#ffffff',
                  border:
                    selectedNodeId === node.node_id
                      ? '2px solid #2563eb'
                      : finishedNodeIds.includes(node.node_id)
                        ? '2px solid #10b981'
                        : '1px solid #cbd5e1',
                  borderRadius: '11px',
                  padding: '10px 12px',
                  boxShadow: '0 6px 16px rgba(15, 23, 42, 0.06)',
                  cursor: 'grab',
                }"
                @mousedown.stop="startDrag($event, node.node_id)"
                @click.stop="onNodeClick(node.node_id)"
              >
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px">
                  <a-tag :color="nodeTypeColor(node.node_type)" style="margin: 0; font-size: 11px">
                    {{ node.node_type }}
                  </a-tag>
                  <a-button
                    size="small"
                    type="link"
                    style="padding: 0; height: auto; font-size: 11px"
                    @click.stop="startLinkFrom(node.node_id)"
                  >
                    连线 →
                  </a-button>
                </div>
                <div style="font-weight: 700; font-size: 13px; color: #0f172a">
                  {{ node.label || node.node_id }}
                </div>
                <div style="display: flex; justify-content: space-between; align-items: center; font-size: 11px; color: #64748b; margin-top: 4px">
                  <span>out: <code>{{ node.output_key }}</code></span>
                  <span v-if="nodeSnapshots[node.node_id]" style="color: #059669; font-weight: 600">
                    ✔ {{ nodeSnapshots[node.node_id].durationMs }}ms
                  </span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 底部实时流追踪控制台 -->
        <div style="background: #0b1120; color: #e2e8f0; border-radius: 12px; padding: 12px 14px; overflow: hidden">
          <div
            style="
              display: flex;
              flex-wrap: wrap;
              justify-content: space-between;
              align-items: center;
              margin-bottom: 8px;
              gap: 8px;
            "
          >
            <span style="font-weight: 600; font-size: 13px; white-space: nowrap">
              实时运行遥测终端 (节点: {{ hitEngineNode }}<span v-if="totalRunDurationMs"> · 总耗时 {{ totalRunDurationMs }} ms</span>)
            </span>
            <div style="display: flex; flex-wrap: wrap; gap: 6px; flex: 1; justify-content: flex-end; min-width: 240px">
              <a-input
                v-model:value="testInputQuery"
                size="small"
                style="flex: 1; min-width: 150px; max-width: 250px"
                placeholder="试运行 query / input..."
              />
              <a-input
                v-model:value="extraInputsJson"
                size="small"
                style="width: 150px"
                placeholder='如 {"score":92}'
              />
            </div>
          </div>
          <div style="max-height: 165px; overflow-y: auto; font-family: monospace; font-size: 12px; line-height: 1.65">
            <div v-if="traceLogs.length === 0" style="color: #64748b">
              点击右上角「▶ 流式试运行」实时观测每个 DAG 节点的编译执行，执行完成后点击节点可查看该节点输出快照...
            </div>
            <div v-for="(log, idx) in traceLogs" :key="idx">{{ log }}</div>
          </div>
        </div>
      </a-col>

      <a-col :xs="24" :lg="8">
        <!-- 选中节点的最近一次运行输出快照 -->
        <a-card
          v-if="selectedNode && nodeSnapshots[selectedNode.node_id]"
          size="small"
          title="本次运行节点快照"
          style="margin-bottom: 12px; border-radius: 10px; border-color: #86efac; background: #f0fdf4"
        >
          <template #extra>
            <a-tag color="success">{{ nodeSnapshots[selectedNode.node_id].durationMs }} ms</a-tag>
          </template>
          <div style="font-size: 11.5px; color: #166534; font-family: monospace; white-space: pre-wrap; max-height: 110px; overflow-y: auto">
            {{ nodeSnapshots[selectedNode.node_id].outputPreview || '(无文本输出)' }}
          </div>
        </a-card>

        <a-card size="small" title="工作流基础信息与有向边" style="margin-bottom: 12px; border-radius: 10px">
          <a-form layout="vertical">
            <a-row :gutter="8">
              <a-col :span="12">
                <a-form-item label="工作流编码" style="margin-bottom: 8px" required>
                  <a-input v-model:value="wfMeta.workflowCode" size="small" placeholder="credit_eval_flow" />
                </a-form-item>
              </a-col>
              <a-col :span="12">
                <a-form-item label="工作流名称" style="margin-bottom: 8px" required>
                  <a-input v-model:value="wfMeta.name" size="small" placeholder="知识检索与沙箱计算流" />
                </a-form-item>
              </a-col>
            </a-row>
            <a-form-item label="默认大模型" style="margin-bottom: 8px">
              <a-select v-model:value="wfMeta.defaultModelCode" size="small" allowClear placeholder="选择默认模型">
                <a-select-option v-for="m in models" :key="m.modelCode" :value="m.modelCode">
                  {{ m.name }} ({{ m.modelCode }})
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-form>

          <div style="font-size: 12px; color: #475569; margin-bottom: 4px">当前有向边 ({{ edges.length }})：</div>
          <div style="display: flex; flex-wrap: wrap; gap: 6px">
            <a-tag v-for="(edge, idx) in edges" :key="idx" closable @close.prevent="edges.splice(idx, 1)">
              {{ edge.source_node_id }} → {{ edge.target_node_id }}
            </a-tag>
          </div>
        </a-card>

        <a-card
          v-if="selectedNode"
          size="small"
          :title="`节点属性配置: ${selectedNode.node_id} (${selectedNode.node_type})`"
          style="border-radius: 10px"
        >
          <template #extra>
            <a-button
              v-if="selectedNode.node_type !== 'start'"
              size="small"
              danger
              type="link"
              @click="deleteSelectedNode"
            >
              删除节点
            </a-button>
          </template>

          <a-form layout="vertical">
            <a-row :gutter="8">
              <a-col :span="12">
                <a-form-item label="展示标签 (label)" style="margin-bottom: 8px">
                  <a-input v-model:value="selectedNode.label" size="small" />
                </a-form-item>
              </a-col>
              <a-col :span="12">
                <a-form-item label="上下文输出键 (output_key)" style="margin-bottom: 8px">
                  <a-input v-model:value="selectedNode.output_key" size="small" />
                </a-form-item>
              </a-col>
            </a-row>

            <template v-if="selectedNode.node_type === 'llm'">
              <a-form-item label="System Prompt" style="margin-bottom: 8px">
                <a-textarea v-model:value="selectedNode.system_prompt" :rows="2" />
              </a-form-item>
              <a-form-item label="Prompt 模板 (可用 {query} / {kb_ctx} 等上下文变量)" style="margin-bottom: 8px">
                <a-textarea v-model:value="selectedNode.prompt_template" :rows="3" />
              </a-form-item>
            </template>

            <template v-else-if="selectedNode.node_type === 'knowledge'">
              <a-form-item label="绑定的 LightRAG 知识库编码 (kb_code)" style="margin-bottom: 8px">
                <a-input v-model:value="selectedNode.kb_code" size="small" placeholder="如 arch-spec" />
              </a-form-item>
              <a-form-item label="LightRAG 检索模式" style="margin-bottom: 8px">
                <a-select v-model:value="selectedNode.lightrag_mode" size="small">
                  <a-select-option value="hybrid">hybrid (双路混合)</a-select-option>
                  <a-select-option value="mix">mix (图谱 + 向量)</a-select-option>
                  <a-select-option value="local">local (局部实体)</a-select-option>
                  <a-select-option value="global">global (全局关系)</a-select-option>
                  <a-select-option value="naive">naive (纯向量切片)</a-select-option>
                </a-select>
              </a-form-item>
            </template>

            <template v-else-if="selectedNode.node_type === 'code_sandbox'">
              <a-form-item label="隔离沙箱执行的 Python3 代码 (打印到 stdout 的结果写入 output_key)">
                <a-textarea
                  v-model:value="selectedNode.python_code"
                  :rows="6"
                  style="font-family: monospace; font-size: 12px"
                />
              </a-form-item>
            </template>

            <template v-else-if="selectedNode.node_type === 'condition'">
              <a-form-item label="默认兜底下一跳节点 ID (default_target_node_id)" style="margin-bottom: 8px">
                <a-input v-model:value="selectedNode.default_target_node_id" size="small" />
              </a-form-item>
              <div
                v-for="(br, bIdx) in selectedNode.branches"
                :key="bIdx"
                style="border: 1px dashed #cbd5e1; padding: 6px; border-radius: 6px; margin-bottom: 6px"
              >
                <div style="display: flex; gap: 4px; margin-bottom: 4px">
                  <a-input v-model:value="br.variable_key" size="small" placeholder="变量名" />
                  <a-select v-model:value="br.operator" size="small" style="width: 110px">
                    <a-select-option value="contains">contains</a-select-option>
                    <a-select-option value="equals">equals</a-select-option>
                    <a-select-option value="not_empty">not_empty</a-select-option>
                    <a-select-option value="gt">gt (&gt;)</a-select-option>
                  </a-select>
                </div>
                <div style="display: flex; gap: 4px">
                  <a-input v-model:value="br.expected_value" size="small" placeholder="期望值" />
                  <a-input v-model:value="br.target_node_id" size="small" placeholder="跳转节点ID" />
                  <a-button size="small" danger @click="selectedNode.branches?.splice(bIdx, 1)">×</a-button>
                </div>
              </div>
              <a-button size="small" type="dashed" block @click="addConditionBranch">+ 添加条件分支</a-button>
            </template>

            <template v-else-if="selectedNode.node_type === 'tool'">
              <a-form-item label="选择平台已注册的 API 工具">
                <a-select size="small" placeholder="选择后自动填充工具契约" @change="onBindApiTool">
                  <a-select-option v-for="t in apiTools" :key="t.toolCode" :value="t.toolCode">
                    {{ t.displayName || t.name }} ({{ t.toolCode }})
                  </a-select-option>
                </a-select>
              </a-form-item>
            </template>

            <template v-else-if="selectedNode.node_type === 'end'">
              <a-form-item label="最终输出汇总模板 (answer_template)">
                <a-textarea v-model:value="selectedNode.answer_template" :rows="4" />
              </a-form-item>
            </template>
          </a-form>
        </a-card>
      </a-col>
    </a-row>

    <a-modal v-model:open="importModalOpen" title="导入工作流 DAG JSON" width="600px" @ok="confirmImportJson">
      <a-textarea
        v-model:value="importJsonText"
        :rows="12"
        style="font-family: monospace; font-size: 12px"
        placeholder='粘贴包含 "nodes" 与 "edges" 的 DAG JSON...'
      />
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { message } from 'ant-design-vue';
import {
  http,
  postSseStream,
  type LlmModelItem,
  type MultiResp,
  type ToolPluginItem,
  type WorkflowItem,
} from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

interface DagBranch {
  branch_id: string;
  variable_key: string;
  operator: string;
  expected_value: any;
  target_node_id: string;
}

interface DagNode {
  node_id: string;
  node_type: string;
  label: string;
  output_key: string;
  system_prompt?: string;
  prompt_template?: string;
  python_code?: string;
  kb_code?: string;
  lightrag_mode?: string;
  branches?: DagBranch[];
  default_target_node_id?: string;
  api_tool?: Record<string, any> | null;
  answer_template?: string;
}

interface DagEdge {
  source_node_id: string;
  target_node_id: string;
}

const store = usePlatformStore();
const workflows = ref<WorkflowItem[]>([]);
const models = ref<LlmModelItem[]>([]);
const apiTools = ref<ToolPluginItem[]>([]);
const activeWorkflowCode = ref<string | undefined>(undefined);

const wfMeta = reactive({
  id: undefined as number | undefined,
  workflowCode: 'rag_sandbox_pipeline',
  name: 'LightRAG知识检索与沙箱洞察工作流',
  description: '融合知识图谱检索、Python 沙箱分析与大模型汇总的企业标准 DAG',
  defaultModelCode: 'mock-local',
});

const nodes = ref<DagNode[]>([]);
const edges = ref<DagEdge[]>([]);
const nodePos = reactive<Record<string, { x: number; y: number }>>({});
const zoomScale = ref(1);

const selectedNodeId = ref<string>('n_start');
const linkingSourceId = ref<string | null>(null);
const draggingId = ref<string | null>(null);
const dragStartMouse = reactive({ x: 0, y: 0, origX: 0, origY: 0 });
const canvasRef = ref<HTMLElement | null>(null);

const importModalOpen = ref(false);
const importJsonText = ref('');

const running = ref(false);
const currentRunId = ref('');
const activeRunningNodeId = ref('');
const finishedNodeIds = ref<string[]>([]);
const nodeSnapshots = reactive<Record<string, { durationMs: number; outputPreview: string }>>({});
const totalRunDurationMs = ref(0);
const hitEngineNode = ref('-');
const testInputQuery = ref('请统计沙箱环境指标并结合架构知识库输出评估报告');
const extraInputsJson = ref('{"score": 92}');
const traceLogs = ref<string[]>([]);

const selectedNode = computed(() => nodes.value.find((n) => n.node_id === selectedNodeId.value) || null);

function nodeTypeColor(type: string): string {
  const map: Record<string, string> = {
    start: 'blue',
    knowledge: 'purple',
    code_sandbox: 'cyan',
    llm: 'geekblue',
    tool: 'orange',
    condition: 'gold',
    end: 'green',
  };
  return map[type] || 'default';
}

function adjustZoom(delta: number): void {
  const next = Math.round((zoomScale.value + delta) * 10) / 10;
  zoomScale.value = Math.min(1.4, Math.max(0.6, next));
}

function autoTopologicalLayout(): void {
  if (nodes.value.length === 0) return;
  const inDegree: Record<string, number> = {};
  const adj: Record<string, string[]> = {};
  for (const n of nodes.value) {
    inDegree[n.node_id] = 0;
    adj[n.node_id] = [];
  }
  for (const e of edges.value) {
    if (e.source_node_id in adj && e.target_node_id in inDegree) {
      adj[e.source_node_id].push(e.target_node_id);
      inDegree[e.target_node_id] += 1;
    }
  }

  const levelMap: Record<string, number> = {};
  const queue: string[] = [];
  for (const n of nodes.value) {
    if (inDegree[n.node_id] === 0) {
      queue.push(n.node_id);
      levelMap[n.node_id] = 0;
    }
  }
  if (queue.length === 0) {
    queue.push(nodes.value[0].node_id);
    levelMap[nodes.value[0].node_id] = 0;
  }

  while (queue.length > 0) {
    const cur = queue.shift()!;
    const curLv = levelMap[cur] ?? 0;
    for (const nxt of adj[cur] || []) {
      levelMap[nxt] = Math.max(levelMap[nxt] ?? 0, curLv + 1);
      inDegree[nxt] -= 1;
      if (inDegree[nxt] <= 0) {
        queue.push(nxt);
      }
    }
  }

  const buckets: Record<number, string[]> = {};
  for (const n of nodes.value) {
    const lv = levelMap[n.node_id] ?? 0;
    if (!buckets[lv]) buckets[lv] = [];
    buckets[lv].push(n.node_id);
  }

  for (const [lvStr, ids] of Object.entries(buckets)) {
    const lv = Number(lvStr);
    const totalHeight = ids.length * 115;
    const startY = Math.max(40, Math.round((420 - totalHeight) / 2) + 20);
    ids.forEach((nid, rowIdx) => {
      nodePos[nid] = { x: 40 + lv * 240, y: startY + rowIdx * 115 };
    });
  }
  message.success('已完成 DAG 拓扑自动分层排版');
}

function exportWorkflowJson(): void {
  const dsl = {
    workflow_code: wfMeta.workflowCode,
    name: wfMeta.name,
    nodes: nodes.value,
    edges: edges.value,
    ui_layout: { ...nodePos },
  };
  const blobUrl = URL.createObjectURL(
    new Blob([JSON.stringify(dsl, null, 2)], { type: 'application/json;charset=utf-8' }),
  );
  const link = document.createElement('a');
  link.href = blobUrl;
  link.download = `${wfMeta.workflowCode || 'workflow'}.dag.json`;
  link.click();
  URL.revokeObjectURL(blobUrl);
}

function confirmImportJson(): void {
  try {
    const parsed = JSON.parse(importJsonText.value);
    if (!Array.isArray(parsed.nodes)) {
      message.error('JSON 中缺少 nodes 数组');
      return;
    }
    if (parsed.workflow_code) wfMeta.workflowCode = parsed.workflow_code;
    if (parsed.name) wfMeta.name = parsed.name;
    nodes.value = parsed.nodes;
    edges.value = Array.isArray(parsed.edges) ? parsed.edges : [];
    const savedLayout = parsed.ui_layout || {};
    nodes.value.forEach((n: any, idx: number) => {
      const pos = savedLayout[n.node_id] || n.position;
      if (pos) {
        nodePos[n.node_id] = { x: Number(pos.x ?? 40 + idx * 220), y: Number(pos.y ?? 150) };
      }
    });
    if (Object.keys(savedLayout).length === 0) {
      autoTopologicalLayout();
    }
    if (nodes.value.length > 0) {
      selectedNodeId.value = nodes.value[0].node_id;
    }
    importModalOpen.value = false;
    importJsonText.value = '';
    message.success('已成功导入 DAG 定义');
  } catch {
    message.error('JSON 解析失败，请检查语法');
  }
}

function loadEnterpriseTemplate(): void {
  wfMeta.id = undefined;
  wfMeta.workflowCode = 'rag_sandbox_pipeline';
  wfMeta.name = 'LightRAG检索 + 沙箱计算 + LLM报告流';
  nodes.value = [
    { node_id: 'n_start', node_type: 'start', label: '入口接收参数', output_key: 'init_inputs' },
    {
      node_id: 'n_rag',
      node_type: 'knowledge',
      label: 'LightRAG 图谱检索',
      output_key: 'kb_ctx',
      kb_code: 'arch-spec',
      lightrag_mode: 'hybrid',
    },
    {
      node_id: 'n_sandbox',
      node_type: 'code_sandbox',
      label: 'Python 沙箱指标核算',
      output_key: 'calc_result',
      python_code:
        'import json, os\nctx = json.loads(os.environ.get("WORKFLOW_CONTEXT_JSON", "{}"))\nprint(f"沙箱核算通过 | 输入长度={len(str(ctx.get(\'query\', \'\')))} | QPS容量预估=4500")',
    },
    {
      node_id: 'n_llm',
      node_type: 'llm',
      label: '大模型综合研判',
      output_key: 'llm_summary',
      system_prompt: '你是企业首席架构师，请结合知识库上下文和沙箱核算数据给出简明结论。',
      prompt_template: '用户问题: {query}\n知识库召回: {kb_ctx}\n沙箱计算结果: {calc_result}',
    },
    {
      node_id: 'n_end',
      node_type: 'end',
      label: '标准化交付输出',
      output_key: 'final_report',
      answer_template: '【DAG 综合报告】\n- 沙箱结论: {calc_result}\n- 智能研判: {llm_summary}',
    },
  ];
  edges.value = [
    { source_node_id: 'n_start', target_node_id: 'n_rag' },
    { source_node_id: 'n_rag', target_node_id: 'n_sandbox' },
    { source_node_id: 'n_sandbox', target_node_id: 'n_llm' },
    { source_node_id: 'n_llm', target_node_id: 'n_end' },
  ];
  autoTopologicalLayout();
  selectedNodeId.value = 'n_rag';
}

function createBlankWorkflow(): void {
  wfMeta.id = undefined;
  wfMeta.workflowCode = `flow_${Date.now().toString().slice(-5)}`;
  wfMeta.name = '新建自定义工作流';
  nodes.value = [
    { node_id: 'n_start', node_type: 'start', label: '开始节点', output_key: 'start_out' },
    {
      node_id: 'n_end',
      node_type: 'end',
      label: '结束输出',
      output_key: 'final_out',
      answer_template: '处理完成：{query}',
    },
  ];
  edges.value = [{ source_node_id: 'n_start', target_node_id: 'n_end' }];
  Object.assign(nodePos, {
    n_start: { x: 60, y: 160 },
    n_end: { x: 380, y: 160 },
  });
  selectedNodeId.value = 'n_start';
}

function addNode(type: string, labelPrefix: string): void {
  const id = `n_${type}_${nodes.value.length + 1}`;
  const newNode: DagNode = {
    node_id: id,
    node_type: type,
    label: labelPrefix,
    output_key: `${id}_out`,
    system_prompt: '请根据上下文完成处理。',
    prompt_template: '{query}',
    python_code: 'print("Hello from stateless sandbox")',
    kb_code: 'arch-spec',
    lightrag_mode: 'hybrid',
    branches: [],
    answer_template: '{last_output}',
  };
  nodes.value.push(newNode);
  nodePos[id] = { x: 140 + (nodes.value.length % 4) * 200, y: 70 + ((nodes.value.length * 65) % 260) };
  selectedNodeId.value = id;
}

function deleteSelectedNode(): void {
  const target = selectedNodeId.value;
  nodes.value = nodes.value.filter((n) => n.node_id !== target);
  edges.value = edges.value.filter((e) => e.source_node_id !== target && e.target_node_id !== target);
  if (nodes.value.length > 0) {
    selectedNodeId.value = nodes.value[0].node_id;
  }
}

function addConditionBranch(): void {
  if (!selectedNode.value) return;
  if (!selectedNode.value.branches) {
    selectedNode.value.branches = [];
  }
  selectedNode.value.branches.push({
    branch_id: `br_${selectedNode.value.branches.length + 1}`,
    variable_key: 'query',
    operator: 'contains',
    expected_value: '风险',
    target_node_id: 'n_end',
  });
}

function onBindApiTool(toolCode: unknown): void {
  const found = apiTools.value.find((t) => t.toolCode === String(toolCode));
  if (!found || !selectedNode.value) return;
  selectedNode.value.api_tool = {
    name: found.name,
    display_name: found.displayName,
    description: found.description,
    api_url: found.endpointUrl,
    request_type: found.requestMethod || 'POST',
    api_params: JSON.parse(found.paramMappingsJson || '[]'),
  };
  message.success(`已绑定工具: ${found.displayName || found.name}`);
}

function startLinkFrom(nodeId: string): void {
  linkingSourceId.value = nodeId;
}

function onNodeClick(nodeId: string): void {
  if (linkingSourceId.value && linkingSourceId.value !== nodeId) {
    const exists = edges.value.some(
      (e) => e.source_node_id === linkingSourceId.value && e.target_node_id === nodeId,
    );
    if (!exists) {
      edges.value.push({ source_node_id: linkingSourceId.value, target_node_id: nodeId });
    }
    linkingSourceId.value = null;
  }
  selectedNodeId.value = nodeId;
}

function startDrag(ev: MouseEvent, nodeId: string): void {
  draggingId.value = nodeId;
  const pos = nodePos[nodeId] || { x: 40, y: 40 };
  dragStartMouse.x = ev.clientX;
  dragStartMouse.y = ev.clientY;
  dragStartMouse.origX = pos.x;
  dragStartMouse.origY = pos.y;
}

function onCanvasMouseMove(ev: MouseEvent): void {
  if (!draggingId.value) return;
  const dx = (ev.clientX - dragStartMouse.x) / zoomScale.value;
  const dy = (ev.clientY - dragStartMouse.y) / zoomScale.value;
  nodePos[draggingId.value] = {
    x: Math.max(10, Math.round(dragStartMouse.origX + dx)),
    y: Math.max(10, Math.round(dragStartMouse.origY + dy)),
  };
}

function onCanvasMouseUp(): void {
  draggingId.value = null;
}

function computeEdgePath(srcId: string, dstId: string): string {
  const s = nodePos[srcId] || { x: 40, y: 40 };
  const t = nodePos[dstId] || { x: 260, y: 40 };
  const sx = s.x + 192;
  const sy = s.y + 38;
  const tx = t.x;
  const ty = t.y + 38;
  const midX = (sx + tx) / 2;
  return `M ${sx} ${sy} C ${midX} ${sy}, ${midX} ${ty}, ${tx} ${ty}`;
}

async function loadInitialData(): Promise<void> {
  const [wfRes, modelRes, toolRes] = await Promise.all([
    http.get<MultiResp<WorkflowItem>>('/workflows', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<LlmModelItem>>('/models', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<ToolPluginItem>>('/tools', { params: { spaceId: store.currentSpaceId } }),
  ]);
  workflows.value = wfRes.data.data || [];
  models.value = modelRes.data.data || [];
  apiTools.value = (toolRes.data.data || []).filter((t) => t.toolType === 'API');

  if (workflows.value.length > 0) {
    activeWorkflowCode.value = workflows.value[0].workflowCode;
    applyWorkflowItem(workflows.value[0]);
  } else {
    loadEnterpriseTemplate();
  }
}

function onSelectWorkflow(code: unknown): void {
  const found = workflows.value.find((w) => w.workflowCode === String(code));
  if (found) applyWorkflowItem(found);
}

function applyWorkflowItem(item: WorkflowItem): void {
  wfMeta.id = item.id;
  wfMeta.workflowCode = item.workflowCode;
  wfMeta.name = item.name;
  wfMeta.description = item.description || '';
  wfMeta.defaultModelCode = item.defaultModelCode || 'mock-local';
  Object.keys(nodeSnapshots).forEach((k) => delete nodeSnapshots[k]);
  finishedNodeIds.value = [];
  totalRunDurationMs.value = 0;
  try {
    const parsed = JSON.parse(item.dagDslJson || '{}');
    nodes.value = parsed.nodes || [];
    edges.value = parsed.edges || [];
    const savedLayout = parsed.ui_layout || {};
    nodes.value.forEach((n: any, idx: number) => {
      const pos = savedLayout[n.node_id] || n.position || { x: 40 + idx * 220, y: 140 };
      nodePos[n.node_id] = { x: Number(pos.x ?? 40 + idx * 220), y: Number(pos.y ?? 140) };
    });
    if (nodes.value.length > 0) {
      selectedNodeId.value = nodes.value[0].node_id;
    }
  } catch {
    loadEnterpriseTemplate();
  }
}

async function saveCurrentWorkflow(): Promise<void> {
  if (!wfMeta.workflowCode || !wfMeta.name) {
    message.warning('请填写工作流编码与名称');
    return;
  }
  const dsl = {
    workflow_code: wfMeta.workflowCode,
    name: wfMeta.name,
    nodes: nodes.value,
    edges: edges.value,
    ui_layout: { ...nodePos },
  };
  await http.post('/workflows', {
    id: wfMeta.id,
    spaceId: store.currentSpaceId,
    workflowCode: wfMeta.workflowCode,
    name: wfMeta.name,
    description: wfMeta.description,
    defaultModelCode: wfMeta.defaultModelCode,
    dagDslJson: JSON.stringify(dsl),
    published: true,
  });
  message.success('DAG 工作流已保存至平台数据库');
  const wfRes = await http.get<MultiResp<WorkflowItem>>('/workflows', {
    params: { spaceId: store.currentSpaceId },
  });
  workflows.value = wfRes.data.data || [];
  activeWorkflowCode.value = wfMeta.workflowCode;
}

async function runWorkflowStream(): Promise<void> {
  await saveCurrentWorkflow();
  running.value = true;
  finishedNodeIds.value = [];
  Object.keys(nodeSnapshots).forEach((k) => delete nodeSnapshots[k]);
  totalRunDurationMs.value = 0;
  activeRunningNodeId.value = '';
  traceLogs.value = [`[启动] 开始调度无状态工作流 ${wfMeta.workflowCode}...`];
  const sessionId = `wf_sess_${wfMeta.workflowCode}`;

  let mergedInputs: Record<string, unknown> = {
    query: testInputQuery.value,
    input: testInputQuery.value,
  };
  if (extraInputsJson.value.trim()) {
    try {
      const extraObj = JSON.parse(extraInputsJson.value);
      mergedInputs = { ...extraObj, ...mergedInputs };
    } catch {
      message.error('扩展输入变量 JSON 格式不正确');
      running.value = false;
      return;
    }
  }

  try {
    await postSseStream(
      '/runtimes/workflow-stream',
      {
        spaceId: store.currentSpaceId,
        workflowCode: wfMeta.workflowCode,
        sessionId,
        userId: store.currentUserId,
        inputs: mergedInputs,
      },
      (chunk) => {
        currentRunId.value = chunk.run_id;
        hitEngineNode.value = chunk.node_id;
        if (chunk.event_type === 'NODE_STARTED') {
          const nid = String(chunk.payload?.node_id || '');
          activeRunningNodeId.value = nid;
          traceLogs.value.push(`▶ [节点开始] ${nid} (${chunk.payload?.node_type})`);
        } else if (chunk.event_type === 'NODE_FINISHED') {
          const nid = String(chunk.payload?.node_id || '');
          const nodeMs = Number(chunk.payload?.duration_ms || 1);
          const preview = String(chunk.payload?.output_preview || '');
          if (nid && !finishedNodeIds.value.includes(nid)) {
            finishedNodeIds.value.push(nid);
          }
          if (nid) {
            nodeSnapshots[nid] = { durationMs: nodeMs, outputPreview: preview };
          }
          traceLogs.value.push(`✔ [节点完成 ${nodeMs}ms] ${nid} -> ${preview}`);
        } else if (chunk.event_type === 'RUN_FINISHED') {
          activeRunningNodeId.value = '';
          totalRunDurationMs.value = Number(chunk.payload?.duration_ms || 0);
          traceLogs.value.push(
            `🏁 [流程结束 ${totalRunDurationMs.value}ms] 最终输出: ${chunk.payload?.final_output || ''}`,
          );
        } else if (chunk.event_type === 'RUN_ERROR') {
          activeRunningNodeId.value = '';
          traceLogs.value.push(`✖ [运行错误] ${chunk.delta || chunk.payload?.error}`);
        }
      },
    );
  } catch (err: any) {
    traceLogs.value.push(`✖ [请求异常] ${err?.message || String(err)}`);
  } finally {
    running.value = false;
    activeRunningNodeId.value = '';
  }
}

async function stopWorkflowRun(): Promise<void> {
  if (!currentRunId.value) return;
  await http.post('/runtimes/stop', {
    sessionId: `wf_sess_${wfMeta.workflowCode}`,
    runId: currentRunId.value,
  });
  traceLogs.value.push('⏹ 已向 Redis 总线广播跨节点停止信号');
}

watch(() => store.currentSpaceId, loadInitialData);
onMounted(loadInitialData);
</script>
