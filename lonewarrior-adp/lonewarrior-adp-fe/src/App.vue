<template>
  <a-config-provider
    :theme="{
      token: {
        colorPrimary: '#2563eb',
        borderRadius: 9,
        fontFamily: `'Inter', -apple-system, BlinkMacSystemFont, 'PingFang SC', 'Segoe UI', Roboto, sans-serif`,
      },
    }"
  >
    <a-layout style="min-height: 100vh">
      <a-layout-sider width="244" theme="dark" class="lw-dark-sider">
        <div style="display: flex; flex-direction: column; height: 100%">
          <!-- 品牌区 -->
          <div style="padding: 20px 18px 16px; border-bottom: 1px solid rgba(148, 163, 184, 0.12)">
            <div style="display: flex; align-items: center; gap: 12px; cursor: pointer" @click="router.push('/dashboard')">
              <div
                style="
                  width: 38px;
                  height: 38px;
                  border-radius: 11px;
                  background: linear-gradient(135deg, #3b82f6 0%, #06b6d4 100%);
                  box-shadow: 0 6px 16px rgba(59, 130, 246, 0.4);
                  color: #fff;
                  font-weight: 800;
                  font-size: 15px;
                  letter-spacing: 0.5px;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                "
              >
                LW
              </div>
              <div>
                <div style="font-weight: 700; font-size: 15.5px; color: #f8fafc; line-height: 1.2">
                  LoneWarrior ADP
                </div>
                <div style="font-size: 11px; color: #94a3b8; margin-top: 2px">
                  Stateless AI Dev Platform
                </div>
              </div>
            </div>
          </div>

          <!-- 工作空间切换器 -->
          <div style="padding: 14px 16px 10px">
            <div
              style="
                display: flex;
                justify-content: space-between;
                align-items: center;
                font-size: 11px;
                color: #94a3b8;
                text-transform: uppercase;
                letter-spacing: 0.6px;
                margin-bottom: 7px;
              "
            >
              <span>工作空间 (Workspace)</span>
              <a
                style="color: #38bdf8; font-size: 11.5px; cursor: pointer"
                @click="spaceModalVisible = true"
              >
                + 新建
              </a>
            </div>
            <a-select v-model:value="store.currentSpaceId" style="width: 100%" size="middle">
              <a-select-option v-for="sp in store.spaces" :key="sp.spaceCode" :value="sp.spaceCode">
                {{ sp.name }} ({{ sp.spaceCode }})
              </a-select-option>
            </a-select>
          </div>

          <!-- 主导航菜单 -->
          <div style="flex: 1; overflow-y: auto; padding-top: 4px">
            <a-menu
              :selectedKeys="[activeMenu]"
              theme="dark"
              mode="inline"
              style="border-inline-end: none"
              @click="onMenuClick"
            >
              <a-menu-item key="/dashboard">
                <DashboardOutlined />
                <span>工作台总览 (Overview)</span>
              </a-menu-item>
              <a-menu-item key="/agents">
                <RobotOutlined />
                <span>智能体中心 (Agents)</span>
              </a-menu-item>
              <a-menu-item key="/playground">
                <MessageOutlined />
                <span>流式沙箱调试台</span>
              </a-menu-item>
              <a-menu-item key="/workflows">
                <ApartmentOutlined />
                <span>可视化工作流 (DAG)</span>
              </a-menu-item>
              <a-menu-item key="/models">
                <ThunderboltOutlined />
                <span>大模型中心 (LLMs)</span>
              </a-menu-item>
              <a-menu-item key="/tools">
                <ApiOutlined />
                <span>工具与 MCP 插件</span>
              </a-menu-item>
              <a-menu-item key="/skills-kb">
                <BookOutlined />
                <span>技能包与知识图谱</span>
              </a-menu-item>
            </a-menu>
          </div>

          <!-- 底部无状态引擎状态迷你卡 -->
          <div
            style="
              margin: 12px;
              padding: 12px;
              border-radius: 11px;
              background: rgba(30, 41, 59, 0.65);
              border: 1px solid rgba(148, 163, 184, 0.14);
              color: #cbd5e1;
              font-size: 11.5px;
            "
          >
            <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 6px">
              <span style="display: flex; align-items: center; gap: 7px; font-weight: 600; color: #f8fafc">
                <span :class="['status-dot', store.engineStatus === 'UP' ? 'status-dot-up' : 'status-dot-down']" />
                Engine {{ store.engineStatus }}
              </span>
              <span style="color: #38bdf8; font-family: monospace">{{ store.engineNodeId }}</span>
            </div>
            <div style="color: #94a3b8; font-size: 11px">
              Sandbox: <code style="color: #cbd5e1">{{ store.sandboxMode }}</code> · Sticky Hash
            </div>
          </div>
        </div>
      </a-layout-sider>

      <a-layout style="background: transparent">
        <a-layout-header
          class="lw-glass-header"
          style="
            padding: 0 24px;
            height: 58px;
            line-height: 58px;
            display: flex;
            align-items: center;
            justify-content: space-between;
            position: sticky;
            top: 0;
            z-index: 20;
          "
        >
          <div style="display: flex; align-items: center; gap: 12px; min-width: 0">
            <span style="font-weight: 700; font-size: 15.5px; color: #0f172a; white-space: nowrap">
              {{ currentRouteTitle }}
            </span>
            <span
              style="
                font-size: 12px;
                color: #64748b;
                padding-left: 12px;
                border-left: 1px solid #cbd5e1;
                white-space: nowrap;
                overflow: hidden;
                text-overflow: ellipsis;
              "
            >
              COLA 4.0 管理门户 ⇄ Nginx Sticky Gateway ⇄ 无状态 LangGraph &amp; LightRAG 引擎
            </span>
          </div>

          <div style="display: flex; align-items: center; gap: 10px; flex-shrink: 0">
            <div
              style="
                display: inline-flex;
                align-items: center;
                gap: 7px;
                padding: 4px 12px;
                height: 30px;
                line-height: 22px;
                border-radius: 999px;
                font-size: 12px;
                background: #f1f5f9;
                border: 1px solid #e2e8f0;
                color: #334155;
              "
            >
              <span :class="['status-dot', store.engineStatus === 'UP' ? 'status-dot-up' : 'status-dot-down']" />
              <span>节点: <strong>{{ store.engineNodeId }}</strong></span>
            </div>
            <a-button size="small" @click="store.refreshEngineHealth()">刷新探针</a-button>
          </div>
        </a-layout-header>

        <a-layout-content style="padding: 20px 24px; overflow-y: auto">
          <router-view />
        </a-layout-content>
      </a-layout>
    </a-layout>

    <a-modal v-model:open="spaceModalVisible" title="新建研发工作空间" @ok="createSpace">
      <a-form layout="vertical">
        <a-form-item label="空间唯一编码" required>
          <a-input v-model:value="newSpace.spaceCode" placeholder="例如 risk-team" />
        </a-form-item>
        <a-form-item label="空间名称" required>
          <a-input v-model:value="newSpace.name" placeholder="例如 金融风控AI空间" />
        </a-form-item>
        <a-form-item label="空间类型">
          <a-select v-model:value="newSpace.spaceType">
            <a-select-option value="TEAM">团队协作空间 (TEAM)</a-select-option>
            <a-select-option value="PERSONAL">个人研发空间 (PERSONAL)</a-select-option>
          </a-select>
        </a-form-item>
      </a-form>
    </a-modal>
  </a-config-provider>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { message } from 'ant-design-vue';
import {
  ApartmentOutlined,
  ApiOutlined,
  BookOutlined,
  DashboardOutlined,
  MessageOutlined,
  RobotOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons-vue';
import { http } from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

const store = usePlatformStore();
const route = useRoute();
const router = useRouter();

const spaceModalVisible = ref(false);
const newSpace = reactive({ spaceCode: '', name: '', spaceType: 'TEAM' });

const ROUTE_TITLES: Record<string, string> = {
  '/dashboard': '工作台总览与运行遥测',
  '/agents': '智能体应用中心 (Agent Studio)',
  '/playground': '流式沙箱与长期记忆调试台',
  '/workflows': '可视化 DAG 工作流编排工作室',
  '/models': '大模型注册与测活中心 (Model Hub)',
  '/tools': 'API 工具插件与 MCP 市场',
  '/skills-kb': '技能规范包与 LightRAG 知识图谱',
};

const activeMenu = computed(() => {
  if (route.path.startsWith('/playground')) return '/playground';
  return route.path;
});

const currentRouteTitle = computed(() => ROUTE_TITLES[activeMenu.value] || 'LoneWarrior AI 开发平台');

function onMenuClick(info: { key: string | number }): void {
  router.push(String(info.key));
}

async function createSpace(): Promise<void> {
  if (!newSpace.spaceCode || !newSpace.name) {
    message.warning('请填写空间编码与名称');
    return;
  }
  await http.post('/spaces', newSpace);
  message.success('工作空间已保存');
  spaceModalVisible.value = false;
  await store.loadSpaces();
  store.currentSpaceId = newSpace.spaceCode;
}

onMounted(async () => {
  await store.loadSpaces();
  await store.refreshEngineHealth();
});
</script>
