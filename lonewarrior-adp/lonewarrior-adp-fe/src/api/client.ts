import axios from 'axios';
import { message } from 'ant-design-vue';

export interface SingleResp<T> {
  success: boolean;
  errCode?: string;
  errMessage?: string;
  data: T;
}

export interface MultiResp<T> {
  success: boolean;
  data: T[];
}

export interface PageResult<T> {
  pageNumber: number;
  pageSize: number;
  total: number;
  content: T[];
}

export interface SpaceItem {
  id?: number;
  spaceCode: string;
  name: string;
  spaceType: string;
  description?: string;
  ownerUserId?: string;
}

export interface LlmModelItem {
  id?: number;
  spaceId: string;
  modelCode: string;
  name: string;
  provider: string;
  modelName: string;
  modelType: string;
  baseUrl: string;
  apiKey?: string;
  contextLength?: number;
  maxTokens?: number;
  enabled?: boolean;
}

export interface ToolPluginItem {
  id?: number;
  spaceId: string;
  toolCode: string;
  name: string;
  displayName: string;
  toolType: 'API' | 'MCP';
  description: string;
  endpointUrl: string;
  requestMethod?: string;
  inputSchemaJson?: string;
  paramMappingsJson?: string;
  authConfigJson?: string;
  requireApproval?: boolean;
  published?: boolean;
}

export interface SkillPackageItem {
  id?: number;
  spaceId: string;
  skillCode: string;
  name: string;
  description?: string;
  skillMarkdown: string;
  fileTreeJson?: string;
  published?: boolean;
}

export interface KnowledgeDocItem {
  id?: number;
  spaceId: string;
  kbCode: string;
  title: string;
  content: string;
  tags?: string;
}

export interface LightRagOperatePayload {
  spaceId: string;
  kbCode?: string;
  kbCodes?: string[];
  query?: string;
  mode?: 'naive' | 'local' | 'global' | 'hybrid' | 'mix';
  modelCode?: string;
  onlyNeedContext?: boolean;
  topK?: number;
}

export interface WorkflowItem {
  id?: number;
  spaceId: string;
  workflowCode: string;
  name: string;
  description?: string;
  defaultModelCode?: string;
  dagDslJson: string;
  published?: boolean;
}

export interface AgentAppItem {
  id?: number;
  spaceId: string;
  agentCode: string;
  name: string;
  description?: string;
  icon?: string;
  agentType: 'REACT_AGENT' | 'WORKFLOW_AGENT' | 'MULTI_AGENT';
  status?: 'DRAFT' | 'PUBLISHED' | 'OFFLINE';
  modelCode: string;
  systemPrompt?: string;
  welcomeMessage?: string;
  suggestedQuestionsJson?: string;
  toolCodesJson?: string;
  skillCodesJson?: string;
  kbCodesJson?: string;
  workflowCode?: string;
  subAgentCodesJson?: string;
  sandboxEnabled?: boolean;
  sandboxApprovalRequired?: boolean;
  longTermMemoryEnabled?: boolean;
  variablesJson?: string;
  apiKey?: string;
  updatedAt?: string;
}

export interface RunRecordItem {
  id: number;
  runId: string;
  spaceId: string;
  targetType: 'AGENT' | 'WORKFLOW' | 'OPEN_API' | string;
  targetCode: string;
  sessionId: string;
  userId: string;
  engineNodeId: string;
  status: 'SUCCESS' | 'ERROR' | string;
  durationMs: number;
  toolCallCount: number;
  estimatedTokens: number;
  queryPreview?: string;
  errorMessage?: string;
  createdAt?: string;
}

export interface DashboardOverviewData {
  spaceId: string;
  agentTotal: number;
  agentPublished: number;
  workflowTotal: number;
  modelTotal: number;
  toolTotal: number;
  skillTotal: number;
  knowledgeDocTotal: number;
  lightRagWorkspaceTotal: number;
  runTotal: number;
  runSuccessCount: number;
  successRate: number;
  avgDurationMs: number;
  activeEngineNodeId: string;
  engineStatus: string;
  engineNodeHits: Record<string, number>;
  recentRuns: RunRecordItem[];
}

export interface ModelPingResult {
  reachable: boolean;
  model_name: string;
  latency_ms: number;
  reply_preview?: string;
  error?: string | null;
  node_id: string;
}

export interface LightRagGraphNode {
  entity_id: string;
  entity_type: string;
  description: string;
  source_title: string;
  degree: number;
}

export interface LightRagGraphEdge {
  source: string;
  target: string;
  weight: number;
  keywords: string;
  description: string;
}

export interface LightRagGraphSnapshot {
  space_id: string;
  kb_code: string;
  total_nodes: number;
  total_edges: number;
  nodes: LightRagGraphNode[];
  edges: LightRagGraphEdge[];
  node_id: string;
}

export interface SandboxFilePreview {
  file_name: string;
  relative_path: string;
  size_bytes: number;
  preview_kind: 'markdown' | 'csv' | 'json' | 'code' | 'text' | 'binary';
  language: string;
  content: string;
  truncated: boolean;
}

export interface OpenApiChatResult {
  runId: string;
  sessionId: string;
  agentCode: string;
  answer: string;
  thinking?: string;
  toolCalls?: Array<Record<string, any>>;
  artifacts?: Array<Record<string, any>>;
  engineNodeId?: string;
  durationMs?: number;
  toolCallCount?: number;
}

export interface ChatSessionItem {
  id?: number;
  sessionCode: string;
  spaceId: string;
  agentCode: string;
  userId: string;
  title: string;
  pinned?: boolean;
}

export interface PersistedChatMessage {
  role: 'system' | 'user' | 'assistant' | 'tool';
  content: string;
  reasoning_content?: string | null;
  tool_calls?: Array<{ call_id: string; tool_name: string; arguments: Record<string, any> }>;
  tool_call_id?: string | null;
  name?: string | null;
}

export interface StreamChunkEvent {
  event_type: string;
  run_id: string;
  session_id: string;
  node_id: string;
  sequence: number;
  delta?: string;
  tool_name?: string;
  tool_call_id?: string;
  payload?: Record<string, any>;
}

export const http = axios.create({
  baseURL: '/api/adp',
  timeout: 60000,
});

export const openApiHttp = axios.create({
  baseURL: '/open-api',
  timeout: 120000,
});

// 统一解析后端标准错误体 (code/type/level/description/message) 与 COLA errMessage。
http.interceptors.response.use(
  (response) => {
    const data = response.data;
    if (
      data &&
      typeof data === 'object' &&
      !(data instanceof Blob) &&
      'success' in data &&
      data.success === false
    ) {
      const errText = data.errMessage || data.message || '请求业务校验失败';
      message.error(errText);
      return Promise.reject(new Error(errText));
    }
    return response;
  },
  (error) => {
    const respData = error?.response?.data;
    let errText = error?.message || '网络请求异常';
    if (respData && typeof respData === 'object') {
      errText = respData.message || respData.errMessage || respData.detail || errText;
    }
    message.error(errText);
    return Promise.reject(error);
  },
);

async function consumeSseResponse(
  response: Response,
  onChunk: (chunk: StreamChunkEvent) => void,
): Promise<void> {
  if (!response.ok || !response.body) {
    const errText = await response.text();
    throw new Error(`SSE 请求失败 (${response.status}): ${errText}`);
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder('utf-8');
  let buffer = '';

  while (true) {
    const { value, done } = await reader.read();
    if (done) {
      break;
    }
    buffer += decoder.decode(value, { stream: true });
    const lines = buffer.split('\n');
    buffer = lines.pop() || '';

    for (const rawLine of lines) {
      const trimmed = rawLine.trim();
      if (!trimmed.startsWith('data:')) {
        continue;
      }
      const jsonStr = trimmed.slice(5).trim();
      if (!jsonStr) {
        continue;
      }
      try {
        const parsed = JSON.parse(jsonStr) as StreamChunkEvent;
        onChunk(parsed);
      } catch {
        // 忽略非 JSON 心跳注释帧
      }
    }
  }
}

/**
 * 原生 fetch + ReadableStream 解析 POST SSE 流，确保在 Nginx 零缓冲下逐帧实时回调。
 */
export async function postSseStream(
  path: string,
  body: Record<string, unknown>,
  onChunk: (chunk: StreamChunkEvent) => void,
  signal?: AbortSignal,
): Promise<void> {
  const response = await fetch(`/api/adp${path}`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      'X-Session-Id': String(body.sessionId || ''),
      'X-User-Id': String(body.userId || 'admin'),
    },
    body: JSON.stringify(body),
    signal,
  });
  await consumeSseResponse(response, onChunk);
}

/**
 * SSE 断线重连：从外部 Redis 总线重放 afterSequence 之后的历史帧并续接实时流。
 */
export async function reconnectSseStream(
  sessionId: string,
  runId: string,
  afterSequence: number,
  onChunk: (chunk: StreamChunkEvent) => void,
  signal?: AbortSignal,
): Promise<void> {
  const query = new URLSearchParams({
    sessionId,
    runId,
    afterSequence: String(afterSequence),
  });
  const response = await fetch(`/api/adp/runtimes/reconnect?${query.toString()}`, {
    method: 'GET',
    headers: {
      Accept: 'text/event-stream',
      'X-Session-Id': sessionId,
    },
    signal,
  });
  await consumeSseResponse(response, onChunk);
}
