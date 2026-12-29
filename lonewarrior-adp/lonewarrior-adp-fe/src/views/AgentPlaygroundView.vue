<template>
  <a-row :gutter="16" style="height: calc(100vh - 98px)">
    <!-- 左栏：智能体切换与星标粘性会话列表 -->
    <a-col :span="5" style="height: 100%">
      <div class="page-card" style="height: 100%; display: flex; flex-direction: column; padding: 16px">
        <div style="font-weight: 700; font-size: 13.5px; margin-bottom: 8px; color: #0f172a">调试目标智能体</div>
        <a-select v-model:value="activeAgentCode" style="width: 100%; margin-bottom: 14px" @change="onAgentChange">
          <a-select-option v-for="ag in agents" :key="ag.agentCode" :value="ag.agentCode">
            {{ ag.name }}
          </a-select-option>
        </a-select>

        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px">
          <span style="font-size: 12.5px; color: #64748b; font-weight: 600">会话列表 (Sticky Key)</span>
          <a-button size="small" type="primary" ghost @click="createNewSession">+ 新会话</a-button>
        </div>

        <div style="flex: 1; overflow-y: auto; padding-right: 2px">
          <div
            v-for="sess in sessions"
            :key="sess.sessionCode"
            style="
              padding: 9px 10px;
              border-radius: 10px;
              cursor: pointer;
              margin-bottom: 7px;
              border: 1px solid;
              display: flex;
              justify-content: space-between;
              align-items: center;
              gap: 6px;
              transition: all 0.15s ease;
            "
            :style="{
              background: sess.sessionCode === currentSessionId ? '#eff6ff' : '#ffffff',
              borderColor: sess.sessionCode === currentSessionId ? '#60a5fa' : '#e2e8f0',
            }"
            @click="selectSession(sess.sessionCode)"
          >
            <div style="min-width: 0; flex: 1">
              <div
                style="
                  font-size: 13px;
                  font-weight: 600;
                  color: #0f172a;
                  overflow: hidden;
                  text-overflow: ellipsis;
                  white-space: nowrap;
                "
              >
                <span v-if="sess.pinned" style="color: #f59e0b; margin-right: 4px">★</span>{{ sess.title }}
              </div>
              <div style="font-size: 11px; color: #64748b; margin-top: 2px; font-family: monospace">
                {{ sess.sessionCode }}
              </div>
            </div>

            <a-space :size="2" @click.stop>
              <a-tooltip :title="sess.pinned ? '取消置顶' : '置顶会话'">
                <a-button
                  size="small"
                  type="text"
                  :style="{ color: sess.pinned ? '#f59e0b' : '#94a3b8', padding: '0 4px' }"
                  @click="togglePinSession(sess)"
                >
                  ★
                </a-button>
              </a-tooltip>
              <a-tooltip title="重命名">
                <a-button size="small" type="text" style="padding: 0 4px" @click="openRenameModal(sess)">✎</a-button>
              </a-tooltip>
              <a-popconfirm title="确认删除该会话及外部历史消息？" @confirm="deleteSession(sess.sessionCode)">
                <a-button size="small" type="text" danger style="padding: 0 4px">×</a-button>
              </a-popconfirm>
            </a-space>
          </div>
        </div>
      </div>
    </a-col>

    <!-- 中栏：SSE 流式对话、可折叠思考/工具卡片、代码块复制与遥测角标 -->
    <a-col :span="12" style="height: 100%">
      <div class="page-card" style="height: 100%; display: flex; flex-direction: column; padding: 16px 18px">
        <div
          style="
            padding-bottom: 12px;
            border-bottom: 1px solid #f1f5f9;
            display: flex;
            flex-wrap: wrap;
            justify-content: space-between;
            align-items: center;
            gap: 8px;
          "
        >
          <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap">
            <span style="font-weight: 700; font-size: 16px; color: #0f172a">
              {{ currentAgent?.name || '请选择智能体' }}
            </span>
            <a-tag color="blue" style="margin: 0">Sticky: {{ currentSessionId }}</a-tag>
            <a-tag v-if="currentAgent?.modelCode" color="purple" style="margin: 0">
              {{ currentAgent.modelCode }}
            </a-tag>
          </div>
          <a-tag v-if="lastEngineNode" color="geekblue" style="margin: 0">执行节点: {{ lastEngineNode }}</a-tag>
        </div>

        <div
          ref="chatScrollRef"
          style="flex: 1; overflow-y: auto; padding: 14px 4px"
          @click="onMarkdownClick"
        >
          <!-- 开场欢迎与推荐提问胶囊 -->
          <div
            v-if="currentAgent?.welcomeMessage"
            style="
              background: linear-gradient(135deg, #f8fafc, #eff6ff);
              border: 1px solid #dbeafe;
              padding: 13px 15px;
              border-radius: 12px;
              margin-bottom: 16px;
              font-size: 13px;
              color: #1e293b;
            "
          >
            {{ currentAgent.welcomeMessage }}
            <div v-if="suggestedQuestions.length" style="margin-top: 10px; display: flex; flex-wrap: wrap; gap: 7px">
              <span
                v-for="q in suggestedQuestions"
                :key="q"
                class="filter-pill"
                style="background: #ffffff; border-color: #bfdbfe; color: #1d4ed8; font-size: 12px"
                @click="inputQuery = q"
              >
                {{ q }}
              </span>
            </div>
          </div>

          <!-- 消息流 -->
          <div v-for="(msg, idx) in chatMessages" :key="idx" style="margin-bottom: 18px">
            <!-- 用户消息气泡 -->
            <div v-if="msg.role === 'user'" style="display: flex; justify-content: flex-end">
              <div
                style="
                  background: linear-gradient(135deg, #2563eb, #1d4ed8);
                  color: #fff;
                  padding: 10px 15px;
                  border-radius: 14px 14px 3px 14px;
                  max-width: 84%;
                  white-space: pre-wrap;
                  font-size: 13.5px;
                  box-shadow: 0 4px 12px rgba(37, 99, 235, 0.2);
                "
              >
                {{ msg.content }}
              </div>
            </div>

            <!-- 助手消息卡片 -->
            <div
              v-else
              style="
                background: #ffffff;
                border: 1px solid #e2e8f0;
                border-radius: 14px;
                padding: 13px 16px;
                box-shadow: 0 2px 10px rgba(15, 23, 42, 0.025);
              "
            >
              <div v-if="msg.memoryPreview?.length" style="margin-bottom: 8px">
                <a-tag color="purple">已召回外部长期记忆 ({{ msg.memoryPreview.length }} 条)</a-tag>
              </div>

              <!-- 可折叠深度思考过程 -->
              <div
                v-if="msg.thinking"
                style="
                  background: #f8fafc;
                  border: 1px solid #e2e8f0;
                  border-left: 3px solid #6366f1;
                  border-radius: 8px;
                  margin-bottom: 10px;
                  overflow: hidden;
                "
              >
                <div
                  style="
                    padding: 6px 10px;
                    font-size: 12px;
                    font-weight: 600;
                    color: #4f46e5;
                    cursor: pointer;
                    display: flex;
                    justify-content: space-between;
                    align-items: center;
                    user-select: none;
                  "
                  @click="msg.thinkingCollapsed = !msg.thinkingCollapsed"
                >
                  <span>🧠 深度思考推理过程 ({{ msg.thinking.length }} 字)</span>
                  <span style="color: #94a3b8">{{ msg.thinkingCollapsed ? '展开 ▾' : '收起 ▴' }}</span>
                </div>
                <div
                  v-show="!msg.thinkingCollapsed"
                  style="
                    padding: 6px 10px 10px;
                    font-size: 12px;
                    color: #475569;
                    white-space: pre-wrap;
                    border-top: 1px dashed #e2e8f0;
                  "
                >
                  {{ msg.thinking }}
                </div>
              </div>

              <!-- 可折叠工具调用步骤卡 -->
              <div v-for="(tc, tIdx) in msg.toolLogs" :key="tIdx" style="margin-bottom: 8px">
                <div
                  style="
                    background: #f8fafc;
                    border: 1px solid #cbd5e1;
                    border-radius: 8px;
                    font-size: 12px;
                    overflow: hidden;
                  "
                >
                  <div
                    style="
                      padding: 6px 10px;
                      display: flex;
                      justify-content: space-between;
                      align-items: center;
                      cursor: pointer;
                    "
                    @click="tc.collapsed = !tc.collapsed"
                  >
                    <span style="font-weight: 600; color: #0369a1">
                      🔧 工具执行: <code>{{ tc.name }}</code>
                    </span>
                    <span>
                      <a-tag :color="tc.result ? 'success' : 'processing'" style="margin: 0">
                        {{ tc.result ? '已完成' : '运行中' }}
                      </a-tag>
                      <span style="color: #94a3b8; margin-left: 6px">{{ tc.collapsed ? '▾' : '▴' }}</span>
                    </span>
                  </div>
                  <div v-show="!tc.collapsed" style="padding: 6px 10px 8px; border-top: 1px dashed #e2e8f0">
                    <div v-if="tc.args" style="color: #64748b; word-break: break-all">
                      入参: <code>{{ tc.args }}</code>
                    </div>
                    <div
                      v-if="tc.result"
                      style="
                        color: #15803d;
                        margin-top: 4px;
                        word-break: break-all;
                        max-height: 140px;
                        overflow-y: auto;
                        white-space: pre-wrap;
                      "
                    >
                      输出: {{ tc.result }}
                    </div>
                  </div>
                </div>
              </div>

              <!-- 高危操作人工审批挂起卡片 -->
              <div
                v-if="msg.pendingApprovalRunId"
                style="
                  background: #fff7ed;
                  border: 1px solid #fdba74;
                  border-radius: 10px;
                  padding: 10px 12px;
                  margin-bottom: 10px;
                "
              >
                <div style="font-weight: 700; color: #c2410c; margin-bottom: 6px">
                  ⚠ 高危工具人工审批（状态快照已落外部 DB，支持跨节点恢复）
                </div>
                <div style="font-size: 12px; color: #7c2d12; margin-bottom: 8px; word-break: break-all">
                  {{ msg.approvalDetail }}
                </div>
                <a-space>
                  <a-button type="primary" size="small" @click="submitApproval(msg, true)">批准并继续执行</a-button>
                  <a-button danger size="small" @click="submitApproval(msg, false)">拒绝执行</a-button>
                </a-space>
              </div>

              <!-- 沙箱新产出的文件产物：支持直接预览或下载 -->
              <div v-if="msg.artifacts.length" style="margin-bottom: 10px; display: flex; gap: 8px; flex-wrap: wrap">
                <a-space
                  v-for="art in msg.artifacts"
                  :key="art"
                  size="small"
                  style="
                    background: #f0fdf4;
                    border: 1px solid #86efac;
                    padding: 4px 10px;
                    border-radius: 8px;
                    font-size: 12px;
                  "
                >
                  <span style="color: #166534; font-weight: 600">📄 {{ art }}</span>
                  <a style="color: #2563eb" @click="openSandboxPreview(art)">预览</a>
                  <a style="color: #059669" @click="downloadArtifact(art)">下载</a>
                </a-space>
              </div>

              <div class="markdown-body" v-html="renderMarkdown(msg.content)" />

              <!-- 底部运行遥测指标与快捷动作栏 -->
              <div
                v-if="msg.content || msg.telemetry"
                style="
                  margin-top: 10px;
                  padding-top: 8px;
                  border-top: 1px solid #f1f5f9;
                  display: flex;
                  flex-wrap: wrap;
                  justify-content: space-between;
                  align-items: center;
                  gap: 8px;
                  font-size: 11.5px;
                  color: #64748b;
                "
              >
                <div>
                  <template v-if="msg.telemetry">
                    节点 <code>{{ msg.telemetry.nodeId }}</code> · 耗时
                    <strong>{{ msg.telemetry.durationMs }} ms</strong> · 工具
                    <strong>{{ msg.telemetry.toolCallCount }}</strong> 次 · ~{{ msg.telemetry.estimatedTokens }} tok
                  </template>
                </div>
                <a-space :size="8">
                  <a v-if="msg.content" style="color: #64748b" @click="copyPlainText(msg.content)">复制全文</a>
                  <a
                    v-if="!streaming && findPreviousUserQuery(idx)"
                    style="color: #2563eb"
                    @click="regenerateFromIndex(idx)"
                  >
                    ↻ 重新生成
                  </a>
                </a-space>
              </div>
            </div>
          </div>
        </div>

        <!-- 输入框（Enter 发送，Shift+Enter 换行） -->
        <div style="padding-top: 10px; border-top: 1px solid #f1f5f9">
          <div v-if="pendingUploadedFiles.length" style="margin-bottom: 6px">
            <a-tag
              v-for="fn in pendingUploadedFiles"
              :key="fn"
              closable
              color="cyan"
              @close="pendingUploadedFiles = pendingUploadedFiles.filter((x) => x !== fn)"
            >
              已挂载沙箱附件: /workspace/{{ fn }}
            </a-tag>
          </div>
          <div style="display: flex; gap: 8px; align-items: flex-end">
            <a-textarea
              v-model:value="inputQuery"
              :auto-size="{ minRows: 2, maxRows: 5 }"
              placeholder="输入消息提问（Enter 直接发送，Shift+Enter 换行；右侧可上传数据文件供沙箱分析）"
              @keydown="onInputKeydown"
            />
            <div style="display: flex; flex-direction: column; gap: 6px">
              <a-button type="primary" :loading="streaming" style="height: 36px; padding: 0 18px" @click="sendChat()">
                发送
              </a-button>
              <a-button v-if="streaming" danger size="small" @click="stopCurrentRun">■ 停止</a-button>
            </div>
          </div>
        </div>
      </div>
    </a-col>

    <!-- 右栏：隔离沙箱工作区文件(带在线预览) & 外部长期记忆透视 -->
    <a-col :span="7" style="height: 100%">
      <div class="page-card" style="height: 100%; overflow-y: auto; padding: 14px 16px">
        <a-tabs v-model:activeKey="rightTab" size="small">
          <a-tab-pane key="sandbox" tab="隔离沙箱 (/workspace)">
            <div style="margin-bottom: 10px; display: flex; justify-content: space-between; align-items: center">
              <a-upload :show-upload-list="false" :before-upload="handleSandboxUpload">
                <a-button type="primary" size="small">+ 上传文件至沙箱</a-button>
              </a-upload>
              <a-button size="small" @click="refreshSandboxFiles">刷新</a-button>
            </div>
            <div style="font-size: 11.5px; color: #64748b; margin-bottom: 10px">
              白名单门禁保护：AI 仅能访问当前会话沙箱，支持 CSV 表格 / JSON / 代码安全在线预览。
            </div>
            <a-empty v-if="!sandboxFiles.length" description="当前会话沙箱暂无文件" />
            <div
              v-for="f in sandboxFiles"
              :key="f.sandbox_view_path"
              style="
                padding: 9px 11px;
                border: 1px solid #e2e8f0;
                border-radius: 10px;
                margin-bottom: 8px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                gap: 8px;
              "
            >
              <div style="min-width: 0; flex: 1">
                <div
                  style="
                    font-size: 13px;
                    font-weight: 600;
                    color: #0f172a;
                    overflow: hidden;
                    text-overflow: ellipsis;
                    white-space: nowrap;
                  "
                >
                  {{ f.file_name }}
                </div>
                <div style="font-size: 11px; color: #64748b">
                  <code>{{ f.sandbox_view_path }}</code> · {{ f.size_bytes }} B
                </div>
              </div>
              <a-space :size="4">
                <a-button size="small" type="primary" ghost @click="openSandboxPreview(f.sandbox_view_path)">
                  预览
                </a-button>
                <a-button size="small" @click="downloadArtifact(f.sandbox_view_path)">下载</a-button>
              </a-space>
            </div>
          </a-tab-pane>

          <a-tab-pane key="memory" tab="外部长期记忆 (DB+Neo4j)">
            <div style="display: flex; gap: 6px; margin-bottom: 10px">
              <a-input v-model:value="newMemoryText" size="small" placeholder="例如：生产核心网关端口是18000" />
              <a-button size="small" type="primary" @click="manualIngestMemory">写入</a-button>
              <a-button size="small" @click="refreshMemories">刷新</a-button>
            </div>

            <div style="font-weight: 600; font-size: 12.5px; margin: 10px 0 6px">Neo4j 实体关系三元组</div>
            <div v-if="!graphTriples.length" style="font-size: 12px; color: #94a3b8; margin-bottom: 10px">
              暂无图谱关系（连接外部 Neo4j 后自动提炼呈现）
            </div>
            <a-tag v-for="(tri, idx) in graphTriples" :key="idx" color="geekblue" style="margin-bottom: 6px">
              {{ tri.source_entity }} —[{{ tri.relation }}]→ {{ tri.target_entity }}
            </a-tag>

            <div style="font-weight: 600; font-size: 12.5px; margin: 12px 0 6px">外部数据库语义长期记忆</div>
            <div
              v-for="mem in semanticMemories"
              :key="mem.memory_id"
              style="
                padding: 8px 10px;
                background: #f8fafc;
                border: 1px solid #e2e8f0;
                border-radius: 8px;
                font-size: 12px;
                margin-bottom: 8px;
              "
            >
              <div>{{ mem.content }}</div>
              <div style="color: #64748b; margin-top: 4px">相关性得分: {{ mem.score }}</div>
            </div>
          </a-tab-pane>
        </a-tabs>
      </div>
    </a-col>
  </a-row>

  <!-- 会话重命名弹窗 -->
  <a-modal v-model:open="renameModalOpen" title="重命名对话会话" @ok="confirmRenameSession">
    <a-input v-model:value="renameTitleInput" placeholder="输入新的会话名称" @pressEnter="confirmRenameSession" />
  </a-modal>

  <!-- 沙箱文件安全在线预览抽屉 -->
  <a-drawer
    v-model:open="previewDrawerOpen"
    :title="`沙箱文件在线预览: ${previewData?.file_name || ''}`"
    width="680"
  >
    <template v-if="previewData">
      <div
        style="
          display: flex;
          justify-content: space-between;
          align-items: center;
          margin-bottom: 12px;
          padding-bottom: 10px;
          border-bottom: 1px solid #e2e8f0;
        "
      >
        <a-space size="small">
          <a-tag color="blue">{{ previewData.preview_kind.toUpperCase() }}</a-tag>
          <span style="font-size: 12px; color: #64748b">
            路径: <code>{{ previewData.relative_path }}</code> · {{ previewData.size_bytes }} B
          </span>
          <a-tag v-if="previewData.truncated" color="warning">已截断前 64KB 预览</a-tag>
        </a-space>

        <a-space size="small">
          <a-radio-group
            v-if="previewData.preview_kind === 'csv'"
            v-model:value="csvViewMode"
            size="small"
            button-style="solid"
          >
            <a-radio-button value="table">表格视图</a-radio-button>
            <a-radio-button value="raw">源码</a-radio-button>
          </a-radio-group>
          <a-button
            v-if="previewData.preview_kind !== 'binary'"
            size="small"
            @click="copyPlainText(previewData.content)"
          >
            复制内容
          </a-button>
          <a-button size="small" type="primary" @click="downloadArtifact(previewTargetPath)">下载文件</a-button>
        </a-space>
      </div>

      <!-- CSV 自动表格渲染 -->
      <div v-if="previewData.preview_kind === 'csv' && csvViewMode === 'table'" style="overflow-x: auto">
        <a-table
          :columns="parsedCsvTable.columns"
          :dataSource="parsedCsvTable.rows"
          size="small"
          bordered
          :pagination="{ pageSize: 15 }"
        />
      </div>

      <!-- Markdown 渲染视图 -->
      <div
        v-else-if="previewData.preview_kind === 'markdown'"
        class="markdown-body"
        style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; padding: 14px"
        v-html="renderMarkdown(previewData.content)"
      />

      <!-- 代码 / JSON / 文本 / 二进制提示视图 -->
      <pre
        v-else
        style="
          background: #0b1120;
          color: #e2e8f0;
          padding: 14px;
          border-radius: 10px;
          font-size: 12.5px;
          line-height: 1.6;
          overflow: auto;
          max-height: calc(100vh - 200px);
        "
      >{{ previewData.content }}</pre>
    </template>
  </a-drawer>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue';
import { useRoute } from 'vue-router';
import { message } from 'ant-design-vue';
import { Marked } from 'marked';
import {
  http,
  postSseStream,
  reconnectSseStream,
  type AgentAppItem,
  type ChatSessionItem,
  type MultiResp,
  type PageResult,
  type PersistedChatMessage,
  type SandboxFilePreview,
  type SingleResp,
  type StreamChunkEvent,
} from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

interface MsgTelemetry {
  nodeId: string;
  durationMs: number;
  toolCallCount: number;
  estimatedTokens: number;
}

interface UiChatMsg {
  role: 'user' | 'assistant';
  content: string;
  thinking: string;
  thinkingCollapsed?: boolean;
  memoryPreview: string[];
  toolLogs: Array<{ id: string; name: string; args: string; result: string; collapsed?: boolean }>;
  artifacts: string[];
  pendingApprovalRunId?: string;
  approvalDetail?: string;
  telemetry?: MsgTelemetry;
}

function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

const customMarked = new Marked({
  renderer: {
    code({ text, lang }: { text: string; lang?: string }): string {
      const language = (lang || 'code').trim() || 'code';
      const encoded = encodeURIComponent(text);
      return `<div class="lw-code-block"><div class="lw-code-header"><span>${escapeHtml(language)}</span><button type="button" class="lw-copy-code-btn" data-copy-code="${encoded}">复制代码</button></div><pre><code>${escapeHtml(text)}</code></pre></div>`;
    },
  },
});

const store = usePlatformStore();
const route = useRoute();

const agents = ref<AgentAppItem[]>([]);
const activeAgentCode = ref<string>('');
const sessions = ref<ChatSessionItem[]>([]);
const currentSessionId = ref<string>('');

const chatMessages = ref<UiChatMsg[]>([]);
const inputQuery = ref('');
const streaming = ref(false);
const activeRunId = ref('');
const lastEngineNode = ref('');
const pendingUploadedFiles = ref<string[]>([]);
const chatScrollRef = ref<HTMLElement | null>(null);

// 会话重命名状态
const renameModalOpen = ref(false);
const renameTargetCode = ref('');
const renameTitleInput = ref('');

// 沙箱在线预览抽屉状态
const previewDrawerOpen = ref(false);
const previewTargetPath = ref('');
const previewData = ref<SandboxFilePreview | null>(null);
const csvViewMode = ref<'table' | 'raw'>('table');

const rightTab = ref('sandbox');
const sandboxFiles = ref<Array<Record<string, any>>>([]);
const semanticMemories = ref<Array<Record<string, any>>>([]);
const graphTriples = ref<Array<Record<string, any>>>([]);
const newMemoryText = ref('');

const currentAgent = computed(() => agents.value.find((a) => a.agentCode === activeAgentCode.value));
const suggestedQuestions = computed<string[]>(() => {
  const raw = currentAgent.value?.suggestedQuestionsJson;
  if (!raw) return [];
  try {
    return JSON.parse(raw);
  } catch {
    return [];
  }
});

const parsedCsvTable = computed(() => {
  const content = previewData.value?.content || '';
  const lines = content
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0);
  if (lines.length === 0) {
    return { columns: [], rows: [] };
  }
  const headers = lines[0].split(',').map((h, idx) => h.trim() || `col_${idx + 1}`);
  const columns = headers.map((title, idx) => ({
    title,
    dataIndex: `c_${idx}`,
    key: `c_${idx}`,
  }));
  const rows = lines.slice(1).map((line, rIdx) => {
    const cells = line.split(',');
    const rowObj: Record<string, string | number> = { key: rIdx };
    headers.forEach((_, cIdx) => {
      rowObj[`c_${cIdx}`] = (cells[cIdx] ?? '').trim();
    });
    return rowObj;
  });
  return { columns, rows };
});

function renderMarkdown(raw: string): string {
  if (!raw) return '';
  return String(customMarked.parse(raw));
}

async function onMarkdownClick(ev: MouseEvent): Promise<void> {
  const target = ev.target as HTMLElement | null;
  if (!target) return;
  const encoded = target.getAttribute('data-copy-code');
  if (encoded !== null) {
    await navigator.clipboard.writeText(decodeURIComponent(encoded));
    message.success('代码片段已复制');
  }
}

async function copyPlainText(text: string): Promise<void> {
  await navigator.clipboard.writeText(text);
  message.success('已复制到剪贴板');
}

function onInputKeydown(ev: KeyboardEvent): void {
  if (ev.key === 'Enter' && !ev.shiftKey && !ev.isComposing) {
    ev.preventDefault();
    sendChat();
  }
}

async function scrollToBottom(): Promise<void> {
  await nextTick();
  if (chatScrollRef.value) {
    chatScrollRef.value.scrollTop = chatScrollRef.value.scrollHeight;
  }
}

async function reloadSessionList(): Promise<void> {
  const res = await http.get<MultiResp<ChatSessionItem>>('/sessions', {
    params: { agentCode: activeAgentCode.value, userId: store.currentUserId },
  });
  sessions.value = res.data.data || [];
}

async function loadAgentsAndInit(): Promise<void> {
  const res = await http.get<SingleResp<PageResult<AgentAppItem>>>('/agents', {
    params: { spaceId: store.currentSpaceId, pageSize: 100 },
  });
  agents.value = res.data.data?.content || [];
  const routeCode = String(route.params.agentCode || '');
  activeAgentCode.value = routeCode || agents.value[0]?.agentCode || '';
  if (activeAgentCode.value) {
    await onAgentChange();
  }
}

async function onAgentChange(): Promise<void> {
  chatMessages.value = [];
  await reloadSessionList();
  if (sessions.value.length === 0) {
    await createNewSession();
  } else {
    await selectSession(sessions.value[0].sessionCode);
  }
}

async function createNewSession(): Promise<void> {
  if (!activeAgentCode.value) return;
  const res = await http.post<SingleResp<ChatSessionItem>>('/sessions', {
    spaceId: store.currentSpaceId,
    agentCode: activeAgentCode.value,
    userId: store.currentUserId,
    title: `会话 #${sessions.value.length + 1}`,
  });
  const created = res.data.data;
  await reloadSessionList();
  await selectSession(created.sessionCode);
}

async function togglePinSession(sess: ChatSessionItem): Promise<void> {
  await http.patch(`/sessions/${sess.sessionCode}`, { pinned: !sess.pinned });
  await reloadSessionList();
}

function openRenameModal(sess: ChatSessionItem): void {
  renameTargetCode.value = sess.sessionCode;
  renameTitleInput.value = sess.title;
  renameModalOpen.value = true;
}

async function confirmRenameSession(): Promise<void> {
  if (!renameTitleInput.value.trim()) {
    message.warning('会话名称不能为空');
    return;
  }
  await http.patch(`/sessions/${renameTargetCode.value}`, { title: renameTitleInput.value.trim() });
  renameModalOpen.value = false;
  message.success('会话名称已更新');
  await reloadSessionList();
}

const TERMINAL_EVENT_TYPES = new Set(['RUN_FINISHED', 'RUN_ERROR', 'APPROVAL_REQUIRED']);

async function selectSession(sessionCode: string): Promise<void> {
  currentSessionId.value = sessionCode;
  chatMessages.value = [];
  await Promise.all([
    loadSessionHistory(sessionCode),
    refreshSandboxFiles(),
    refreshMemories(),
    store.refreshEngineHealth(sessionCode),
  ]);
}

async function deleteSession(sessionCode: string): Promise<void> {
  await http.delete(`/sessions/${sessionCode}`);
  sessions.value = sessions.value.filter((s) => s.sessionCode !== sessionCode);
  message.success('会话及外部历史记录已删除');
  if (currentSessionId.value === sessionCode) {
    if (sessions.value.length > 0) {
      await selectSession(sessions.value[0].sessionCode);
    } else {
      await createNewSession();
    }
  }
}

async function loadSessionHistory(sessionCode: string): Promise<void> {
  try {
    const res = await http.get<SingleResp<{ sessionMessages: PersistedChatMessage[] }>>(
      `/runtimes/sessions/${sessionCode}/messages`,
      { params: { limit: 100 } },
    );
    const rawList = res.data.data?.sessionMessages || [];
    const restored: UiChatMsg[] = [];
    let activeAssistant: UiChatMsg | null = null;

    for (const item of rawList) {
      if (item.role === 'user') {
        activeAssistant = null;
        restored.push({
          role: 'user',
          content: item.content || '',
          thinking: '',
          memoryPreview: [],
          toolLogs: [],
          artifacts: [],
        });
      } else if (item.role === 'assistant') {
        if (!activeAssistant) {
          activeAssistant = {
            role: 'assistant',
            content: '',
            thinking: '',
            thinkingCollapsed: true,
            memoryPreview: [],
            toolLogs: [],
            artifacts: [],
          };
          restored.push(activeAssistant);
        }
        if (item.reasoning_content) {
          activeAssistant.thinking += (activeAssistant.thinking ? '\n' : '') + item.reasoning_content;
        }
        if (item.tool_calls?.length) {
          for (const tc of item.tool_calls) {
            activeAssistant.toolLogs.push({
              id: tc.call_id,
              name: tc.tool_name,
              args: JSON.stringify(tc.arguments || {}),
              result: '',
              collapsed: true,
            });
          }
        }
        if (item.content) {
          activeAssistant.content += (activeAssistant.content ? '\n' : '') + item.content;
        }
      } else if (item.role === 'tool' && activeAssistant) {
        const target =
          activeAssistant.toolLogs.find((t) => t.id === item.tool_call_id) || activeAssistant.toolLogs.at(-1);
        if (target) {
          target.result = item.content || '';
        }
      }
    }
    chatMessages.value = restored;
    await scrollToBottom();
  } catch {
    // 历史加载失败不影响继续发送新消息
  }
}

function handleSseEvent(assistantMsg: UiChatMsg, evt: StreamChunkEvent): void {
  activeRunId.value = evt.run_id;
  lastEngineNode.value = evt.node_id;

  if (evt.event_type === 'MEMORY_RETRIEVED') {
    assistantMsg.memoryPreview = evt.payload?.preview || [];
  } else if (evt.event_type === 'THINKING_DELTA' && evt.delta) {
    assistantMsg.thinking += evt.delta;
  } else if (evt.event_type === 'TEXT_DELTA' && evt.delta) {
    assistantMsg.content += evt.delta;
  } else if (evt.event_type === 'TOOL_CALL_START') {
    assistantMsg.toolLogs.push({
      id: evt.tool_call_id || '',
      name: evt.tool_name || 'tool',
      args: JSON.stringify(evt.payload?.arguments || {}),
      result: '',
      collapsed: false,
    });
  } else if (evt.event_type === 'TOOL_CALL_RESULT') {
    const target = assistantMsg.toolLogs.find((t) => t.id === evt.tool_call_id) || assistantMsg.toolLogs.at(-1);
    if (target) {
      target.result = evt.delta || '';
    }
  } else if (evt.event_type === 'FILE_ARTIFACT') {
    const viewPath = evt.payload?.sandbox_view_path;
    if (viewPath && !assistantMsg.artifacts.includes(viewPath)) {
      assistantMsg.artifacts.push(viewPath);
    }
  } else if (evt.event_type === 'APPROVAL_REQUIRED') {
    assistantMsg.pendingApprovalRunId = evt.run_id;
    assistantMsg.approvalDetail = JSON.stringify(evt.payload?.tool_calls || []);
  } else if (evt.event_type === 'RUN_FINISHED') {
    assistantMsg.telemetry = {
      nodeId: String(evt.payload?.engine_node_id || evt.node_id || '-'),
      durationMs: Number(evt.payload?.duration_ms || 0),
      toolCallCount: Number(evt.payload?.tool_call_count ?? assistantMsg.toolLogs.length),
      estimatedTokens: Number(evt.payload?.estimated_tokens || Math.max(1, Math.floor(assistantMsg.content.length / 2))),
    };
  } else if (evt.event_type === 'RUN_ERROR') {
    assistantMsg.content += `\n\n> 运行异常: ${evt.delta || ''}`;
  }
  scrollToBottom();
}

function findPreviousUserQuery(assistantIdx: number): string {
  for (let i = assistantIdx - 1; i >= 0; i--) {
    if (chatMessages.value[i].role === 'user') {
      return chatMessages.value[i].content;
    }
  }
  return '';
}

async function regenerateFromIndex(assistantIdx: number): Promise<void> {
  const prevQuery = findPreviousUserQuery(assistantIdx);
  if (!prevQuery) return;
  await sendChat(prevQuery);
}

async function sendChat(overrideQuery?: string): Promise<void> {
  const q = (overrideQuery ?? inputQuery.value).trim();
  if (!q || streaming.value || !activeAgentCode.value) return;

  chatMessages.value.push({
    role: 'user',
    content: q,
    thinking: '',
    memoryPreview: [],
    toolLogs: [],
    artifacts: [],
  });
  const assistantMsg: UiChatMsg = {
    role: 'assistant',
    content: '',
    thinking: '',
    thinkingCollapsed: false,
    memoryPreview: [],
    toolLogs: [],
    artifacts: [],
  };
  chatMessages.value.push(assistantMsg);

  const attached = [...pendingUploadedFiles.value];
  pendingUploadedFiles.value = [];
  if (overrideQuery === undefined) {
    inputQuery.value = '';
  }
  streaming.value = true;

  let lastSeq = -1;
  let lastRunId = '';
  let sawTerminal = false;

  const onChunk = (chunk: StreamChunkEvent): void => {
    lastRunId = chunk.run_id || lastRunId;
    if (typeof chunk.sequence === 'number' && chunk.sequence > lastSeq) {
      lastSeq = chunk.sequence;
    }
    if (TERMINAL_EVENT_TYPES.has(chunk.event_type)) {
      sawTerminal = true;
    }
    handleSseEvent(assistantMsg, chunk);
  };

  try {
    await postSseStream(
      '/runtimes/agent-stream',
      {
        spaceId: store.currentSpaceId,
        agentCode: activeAgentCode.value,
        sessionId: currentSessionId.value,
        userId: store.currentUserId,
        query: q,
        uploadedFiles: attached,
      },
      onChunk,
    );
    if (!sawTerminal && lastRunId) {
      message.warning('检测到流连接中断，正在尝试从 Redis 总线自动断点续传...');
      await reconnectSseStream(currentSessionId.value, lastRunId, lastSeq, onChunk);
    }
    await Promise.all([refreshSandboxFiles(), refreshMemories()]);
  } catch (err: any) {
    if (!sawTerminal && lastRunId) {
      try {
        await reconnectSseStream(currentSessionId.value, lastRunId, lastSeq, onChunk);
        await Promise.all([refreshSandboxFiles(), refreshMemories()]);
        return;
      } catch {
        // 重连仍失败时提示原异常
      }
    }
    message.error(err?.message || '流式对话请求失败');
  } finally {
    streaming.value = false;
  }
}

async function submitApproval(targetMsg: UiChatMsg, approved: boolean): Promise<void> {
  const runId = targetMsg.pendingApprovalRunId;
  if (!runId) return;
  targetMsg.pendingApprovalRunId = undefined;
  streaming.value = true;
  try {
    await postSseStream(
      '/runtimes/approval-stream',
      {
        sessionId: currentSessionId.value,
        runId,
        userId: store.currentUserId,
        approved,
        comment: approved ? '前端控制台管理员批准执行' : '前端控制台管理员拒绝执行',
      },
      (chunk) => handleSseEvent(targetMsg, chunk),
    );
    await refreshSandboxFiles();
  } finally {
    streaming.value = false;
  }
}

async function stopCurrentRun(): Promise<void> {
  if (!activeRunId.value) return;
  await http.post('/runtimes/stop', {
    sessionId: currentSessionId.value,
    runId: activeRunId.value,
  });
  message.info('已向无状态引擎集群广播停止指令');
}

async function handleSandboxUpload(file: File): Promise<boolean> {
  const fd = new FormData();
  fd.append('agentCode', activeAgentCode.value);
  fd.append('sessionId', currentSessionId.value);
  fd.append('userId', store.currentUserId);
  fd.append('file', file);
  const res = await http.post<SingleResp<Record<string, any>>>('/runtimes/sandbox/upload', fd);
  const uploadedName = res.data.data?.file_name || file.name;
  if (!pendingUploadedFiles.value.includes(uploadedName)) {
    pendingUploadedFiles.value.push(uploadedName);
  }
  message.success(`已上传至沙箱 /workspace/${uploadedName}`);
  await refreshSandboxFiles();
  return false;
}

async function refreshSandboxFiles(): Promise<void> {
  if (!activeAgentCode.value || !currentSessionId.value) return;
  const res = await http.get<SingleResp<{ sandboxFiles: Array<Record<string, any>> }>>('/runtimes/sandbox/files', {
    params: {
      agentCode: activeAgentCode.value,
      sessionId: currentSessionId.value,
      userId: store.currentUserId,
    },
  });
  sandboxFiles.value = res.data.data?.sandboxFiles || [];
}

async function openSandboxPreview(sandboxPath: string): Promise<void> {
  previewTargetPath.value = sandboxPath;
  csvViewMode.value = 'table';
  const res = await http.get<SingleResp<{ sandboxPreview: SandboxFilePreview }>>('/runtimes/sandbox/preview', {
    params: {
      agentCode: activeAgentCode.value,
      sessionId: currentSessionId.value,
      userId: store.currentUserId,
      filePath: sandboxPath,
    },
  });
  previewData.value = res.data.data?.sandboxPreview || null;
  previewDrawerOpen.value = true;
}

async function downloadArtifact(sandboxPath: string): Promise<void> {
  const res = await http.post(
    '/runtimes/sandbox/download',
    {
      agentCode: activeAgentCode.value,
      sessionId: currentSessionId.value,
      userId: store.currentUserId,
      targetContent: sandboxPath,
    },
    { responseType: 'blob' },
  );
  const blobUrl = URL.createObjectURL(new Blob([res.data]));
  const link = document.createElement('a');
  link.href = blobUrl;
  link.download = sandboxPath.split('/').pop() || 'download.bin';
  link.click();
  URL.revokeObjectURL(blobUrl);
}

async function refreshMemories(): Promise<void> {
  if (!activeAgentCode.value) return;
  const res = await http.get<
    SingleResp<{ semanticMemories: Array<Record<string, any>>; graphTriples: Array<Record<string, any>> }>
  >('/runtimes/memories', {
    params: {
      spaceId: store.currentSpaceId,
      agentCode: activeAgentCode.value,
      userId: store.currentUserId,
    },
  });
  semanticMemories.value = res.data.data?.semanticMemories || [];
  graphTriples.value = res.data.data?.graphTriples || [];
}

async function manualIngestMemory(): Promise<void> {
  if (!newMemoryText.value.trim() || !activeAgentCode.value) return;
  await http.post('/runtimes/memories', {
    spaceId: store.currentSpaceId,
    agentCode: activeAgentCode.value,
    sessionId: currentSessionId.value || 'mem_ingest',
    userId: store.currentUserId,
    targetContent: newMemoryText.value.trim(),
  });
  newMemoryText.value = '';
  message.success('已写入外部长期记忆库与Neo4j');
  await refreshMemories();
}

watch(() => store.currentSpaceId, loadAgentsAndInit);
onMounted(loadAgentsAndInit);
</script>
