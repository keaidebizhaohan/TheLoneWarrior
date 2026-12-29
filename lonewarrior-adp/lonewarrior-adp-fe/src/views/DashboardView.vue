<template>
  <div style="display: flex; flex-direction: column; gap: 18px">
    <!-- 顶部科技渐变欢迎横幅 -->
    <div
      style="
        background: linear-gradient(135deg, #0f172a 0%, #1e3a8a 58%, #0284c7 100%);
        border-radius: 16px;
        padding: 24px 28px;
        color: #fff;
        display: flex;
        flex-wrap: wrap;
        justify-content: space-between;
        align-items: center;
        gap: 16px;
        box-shadow: 0 12px 30px rgba(15, 23, 42, 0.16);
      "
    >
      <div>
        <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 6px">
          <span
            style="
              background: rgba(56, 189, 248, 0.22);
              border: 1px solid rgba(56, 189, 248, 0.45);
              color: #e0f2fe;
              padding: 2px 10px;
              border-radius: 999px;
              font-size: 11.5px;
              font-weight: 600;
            "
          >
            空间: {{ overview.spaceId }}
          </span>
          <span style="font-size: 12px; color: #bae6fd">
            管理面与无状态执行面彻底解耦 · LangGraph + LightRAG + 隔离沙箱
          </span>
        </div>
        <h2 style="margin: 0; font-size: 22px; font-weight: 700; color: #ffffff">
          LoneWarrior 企业级无状态 AI 开发平台
        </h2>
        <div style="margin-top: 6px; font-size: 13px; color: #cbd5e1">
          支持自主 ReAct 智能体、可视化 DAG 工作流、五模式知识图谱与标准 OpenAPI 一键开放接入
        </div>
      </div>

      <a-space wrap>
        <a-button
          type="primary"
          style="background: #38bdf8; border-color: #38bdf8; color: #0f172a; font-weight: 600"
          @click="router.push('/playground')"
        >
          进入流式调试台 →
        </a-button>
        <a-button ghost @click="router.push('/agents')">管理智能体 &amp; OpenAPI</a-button>
        <a-button ghost :loading="loading" @click="loadOverview">刷新大盘</a-button>
      </a-space>
    </div>

    <!-- 4 张核心资产与运行遥测统计卡 -->
    <a-row :gutter="[16, 16]">
      <a-col :xs="24" :sm="12" :lg="6">
        <div class="page-card lw-hover-card" style="cursor: pointer" @click="router.push('/agents')">
          <div style="display: flex; justify-content: space-between; align-items: flex-start">
            <div>
              <div style="font-size: 12.5px; color: #64748b; font-weight: 500">智能体应用 (Agents)</div>
              <div style="font-size: 30px; font-weight: 800; color: #0f172a; margin: 6px 0">
                {{ overview.agentTotal }}
              </div>
            </div>
            <div
              style="
                width: 42px;
                height: 42px;
                border-radius: 12px;
                background: linear-gradient(135deg, #dbeafe, #eff6ff);
                color: #2563eb;
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 20px;
              "
            >
              <RobotOutlined />
            </div>
          </div>
          <div style="font-size: 12px; color: #475569; display: flex; justify-content: space-between">
            <span>已上线开放: <strong style="color: #16a34a">{{ overview.agentPublished }}</strong></span>
            <span style="color: #2563eb">支持 OpenAPI 鉴权</span>
          </div>
        </div>
      </a-col>

      <a-col :xs="24" :sm="12" :lg="6">
        <div class="page-card lw-hover-card" style="cursor: pointer" @click="router.push('/workflows')">
          <div style="display: flex; justify-content: space-between; align-items: flex-start">
            <div>
              <div style="font-size: 12.5px; color: #64748b; font-weight: 500">DAG 工作流与插件生态</div>
              <div style="font-size: 30px; font-weight: 800; color: #0f172a; margin: 6px 0">
                {{ overview.workflowTotal }}
                <span style="font-size: 13px; font-weight: 500; color: #64748b">条工作流</span>
              </div>
            </div>
            <div
              style="
                width: 42px;
                height: 42px;
                border-radius: 12px;
                background: linear-gradient(135deg, #e0e7ff, #eef2ff);
                color: #4f46e5;
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 20px;
              "
            >
              <ApartmentOutlined />
            </div>
          </div>
          <div style="font-size: 12px; color: #475569; display: flex; gap: 12px">
            <span>工具/MCP: <strong>{{ overview.toolTotal }}</strong></span>
            <span>技能包: <strong>{{ overview.skillTotal }}</strong></span>
            <span>模型: <strong>{{ overview.modelTotal }}</strong></span>
          </div>
        </div>
      </a-col>

      <a-col :xs="24" :sm="12" :lg="6">
        <div class="page-card lw-hover-card" style="cursor: pointer" @click="router.push('/skills-kb')">
          <div style="display: flex; justify-content: space-between; align-items: flex-start">
            <div>
              <div style="font-size: 12.5px; color: #64748b; font-weight: 500">LightRAG 图谱与知识库</div>
              <div style="font-size: 30px; font-weight: 800; color: #0f172a; margin: 6px 0">
                {{ overview.lightRagWorkspaceTotal }}
                <span style="font-size: 13px; font-weight: 500; color: #64748b">个图谱库</span>
              </div>
            </div>
            <div
              style="
                width: 42px;
                height: 42px;
                border-radius: 12px;
                background: linear-gradient(135deg, #cffafe, #ecfeff);
                color: #0891b2;
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 20px;
              "
            >
              <BookOutlined />
            </div>
          </div>
          <div style="font-size: 12px; color: #475569; display: flex; justify-content: space-between">
            <span>知识文档: <strong>{{ overview.knowledgeDocTotal }}</strong> 篇</span>
            <span style="color: #0891b2">支持五模式检索 + 拓扑图</span>
          </div>
        </div>
      </a-col>

      <a-col :xs="24" :sm="12" :lg="6">
        <div class="page-card lw-hover-card">
          <div style="display: flex; justify-content: space-between; align-items: flex-start">
            <div>
              <div style="font-size: 12.5px; color: #64748b; font-weight: 500">累计运行与平均延迟</div>
              <div style="font-size: 30px; font-weight: 800; color: #0f172a; margin: 6px 0">
                {{ overview.runTotal }}
                <span style="font-size: 13px; font-weight: 500; color: #64748b">次调度</span>
              </div>
            </div>
            <div
              style="
                width: 42px;
                height: 42px;
                border-radius: 12px;
                background: linear-gradient(135deg, #dcfce7, #f0fdf4);
                color: #16a34a;
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 20px;
              "
            >
              <ThunderboltOutlined />
            </div>
          </div>
          <div style="font-size: 12px; color: #475569; display: flex; justify-content: space-between">
            <span>成功率: <strong style="color: #16a34a">{{ overview.successRate }}%</strong></span>
            <span>平均耗时: <strong>{{ overview.avgDurationMs }} ms</strong></span>
          </div>
        </div>
      </a-col>
    </a-row>

    <!-- 中部：集群节点负载命中分布 & 研发快捷入口 -->
    <a-row :gutter="[16, 16]">
      <a-col :xs="24" :lg="11">
        <div class="page-card" style="height: 100%">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px">
            <div>
              <div style="font-weight: 700; font-size: 15px">无状态引擎集群负载分布 (Sticky Hash)</div>
              <div style="font-size: 12px; color: #64748b">
                Nginx 按 <code>X-Session-Id / X-User-Id</code> 一致性哈希分发至后端 Python 实例
              </div>
            </div>
            <a-tag :color="overview.engineStatus === 'UP' ? 'success' : 'error'">
              当前活跃: {{ overview.activeEngineNodeId }} ({{ overview.engineStatus }})
            </a-tag>
          </div>

          <div v-if="nodeDistribution.length === 0" style="padding: 18px 0; color: #64748b; font-size: 13px">
            暂无运行流量审计记录。前往「流式沙箱调试台」或调用「OpenAPI」发起一次对话后，此处将实时展示各无状态节点的命中占比。
          </div>
          <div v-else style="display: flex; flex-direction: column; gap: 12px; margin-top: 10px">
            <div v-for="item in nodeDistribution" :key="item.nodeId">
              <div style="display: flex; justify-content: space-between; font-size: 12.5px; margin-bottom: 4px">
                <span>
                  <code style="font-weight: 600; color: #1e293b">{{ item.nodeId }}</code>
                </span>
                <span style="color: #475569">{{ item.count }} 次命中 ({{ item.percent }}%)</span>
              </div>
              <a-progress :percent="item.percent" :show-info="false" stroke-color="#2563eb" size="small" />
            </div>
          </div>
        </div>
      </a-col>

      <a-col :xs="24" :lg="13">
        <div class="page-card" style="height: 100%">
          <div style="font-weight: 700; font-size: 15px; margin-bottom: 4px">全链路能力快捷导航</div>
          <div style="font-size: 12px; color: #64748b; margin-bottom: 14px">
            纯开源组件构建，零私有黑盒依赖，随时水平扩展 Python 执行节点
          </div>
          <a-row :gutter="[10, 10]">
            <a-col v-for="nav in quickActions" :key="nav.path" :xs="24" :sm="12">
              <div
                style="
                  padding: 12px 14px;
                  border-radius: 10px;
                  border: 1px solid #e2e8f0;
                  background: #f8fafc;
                  cursor: pointer;
                  transition: all 0.16s ease;
                "
                @click="router.push(nav.path)"
              >
                <div style="font-weight: 600; font-size: 13.5px; color: #0f172a; margin-bottom: 3px">
                  {{ nav.title }}
                </div>
                <div style="font-size: 12px; color: #64748b">{{ nav.desc }}</div>
              </div>
            </a-col>
          </a-row>
        </div>
      </a-col>
    </a-row>

    <!-- 底部：最近运行遥测审计轨迹表 -->
    <div class="page-card">
      <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px">
        <div>
          <div style="font-weight: 700; font-size: 15px">最近运行遥测与 OpenAPI 调用审计轨迹</div>
          <div style="font-size: 12px; color: #64748b">
            自动采集每次 Agent 对话、DAG 工作流执行与外部 OpenAPI 请求的端到端延迟、工具调用次数与执行节点
          </div>
        </div>
      </div>

      <a-table
        :dataSource="overview.recentRuns"
        :columns="runColumns"
        rowKey="id"
        size="small"
        :loading="loading"
        :pagination="{ pageSize: 8 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'targetType'">
            <a-tag
              :color="
                record.targetType === 'OPEN_API'
                  ? 'purple'
                  : record.targetType === 'WORKFLOW'
                    ? 'cyan'
                    : 'blue'
              "
            >
              {{ record.targetType }}
            </a-tag>
          </template>
          <template v-else-if="column.key === 'targetCode'">
            <code style="font-weight: 600">{{ record.targetCode }}</code>
          </template>
          <template v-else-if="column.key === 'engineNodeId'">
            <a-tag color="geekblue">{{ record.engineNodeId || '-' }}</a-tag>
          </template>
          <template v-else-if="column.key === 'telemetry'">
            <span style="font-size: 12px; color: #334155">
              <strong>{{ record.durationMs }}</strong> ms · 工具 <strong>{{ record.toolCallCount }}</strong> 次 · ~{{
                record.estimatedTokens
              }}
              tok
            </span>
          </template>
          <template v-else-if="column.key === 'status'">
            <a-badge
              :status="record.status === 'SUCCESS' ? 'success' : 'error'"
              :text="record.status === 'SUCCESS' ? '成功' : '异常'"
            />
          </template>
          <template v-else-if="column.key === 'queryPreview'">
            <span style="font-size: 12px; color: #475569">{{ record.queryPreview || '-' }}</span>
          </template>
        </template>
      </a-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import { ApartmentOutlined, BookOutlined, RobotOutlined, ThunderboltOutlined } from '@ant-design/icons-vue';
import { http, type DashboardOverviewData, type SingleResp } from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

const store = usePlatformStore();
const router = useRouter();
const loading = ref(false);

const overview = reactive<DashboardOverviewData>({
  spaceId: 'default',
  agentTotal: 0,
  agentPublished: 0,
  workflowTotal: 0,
  modelTotal: 0,
  toolTotal: 0,
  skillTotal: 0,
  knowledgeDocTotal: 0,
  lightRagWorkspaceTotal: 0,
  runTotal: 0,
  runSuccessCount: 0,
  successRate: 100,
  avgDurationMs: 0,
  activeEngineNodeId: '-',
  engineStatus: 'CHECKING',
  engineNodeHits: {},
  recentRuns: [],
});

const quickActions = [
  {
    title: '智能体编排 & OpenAPI 网关',
    desc: '一键签发 lw-sk-... 密钥，生成 cURL / Python / TS 调用代码',
    path: '/agents',
  },
  {
    title: '流式沙箱与长期记忆调试',
    desc: '体验思考流、高危工具审批、沙箱在线预览 CSV/代码与会话置顶',
    path: '/playground',
  },
  {
    title: '可视化 DAG 工作流工作室',
    desc: '支持拓扑自动排版、画布缩放、JSON 导入导出与单节点快照检视',
    path: '/workflows',
  },
  {
    title: 'LightRAG 知识图谱拓扑画布',
    desc: '直传文档建图，交互式可视化浏览实体关系网络与五模式检索',
    path: '/skills-kb',
  },
];

const runColumns = [
  { title: '入口类型', key: 'targetType', width: 110 },
  { title: '目标编码', key: 'targetCode', width: 150 },
  { title: '会话 ID (Sticky Key)', dataIndex: 'sessionId', key: 'sessionId', width: 175 },
  { title: '命中引擎节点', key: 'engineNodeId', width: 140 },
  { title: '遥测指标 (耗时 / 工具 / Token)', key: 'telemetry', width: 230 },
  { title: '请求摘要', key: 'queryPreview', ellipsis: true },
  { title: '状态', key: 'status', width: 85 },
];

const nodeDistribution = computed(() => {
  const entries = Object.entries(overview.engineNodeHits || {});
  const total = entries.reduce((acc, [, v]) => acc + Number(v || 0), 0);
  if (!total) return [];
  return entries.map(([nodeId, count]) => ({
    nodeId,
    count: Number(count),
    percent: Math.round((Number(count) * 1000) / total) / 10,
  }));
});

async function loadOverview(): Promise<void> {
  loading.value = true;
  try {
    const res = await http.get<SingleResp<DashboardOverviewData>>('/runtimes/dashboard', {
      params: { spaceId: store.currentSpaceId },
    });
    if (res.data.data) {
      Object.assign(overview, res.data.data);
    }
  } finally {
    loading.value = false;
  }
}

watch(() => store.currentSpaceId, loadOverview);
onMounted(loadOverview);
</script>
