import { createRouter, createWebHistory } from 'vue-router';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/dashboard' },
    { path: '/dashboard', name: 'dashboard', component: () => import('@/views/DashboardView.vue') },
    { path: '/agents', name: 'agents', component: () => import('@/views/AgentHubView.vue') },
    { path: '/playground/:agentCode?', name: 'playground', component: () => import('@/views/AgentPlaygroundView.vue') },
    { path: '/workflows', name: 'workflows', component: () => import('@/views/WorkflowStudioView.vue') },
    { path: '/models', name: 'models', component: () => import('@/views/ModelHubView.vue') },
    { path: '/tools', name: 'tools', component: () => import('@/views/ToolHubView.vue') },
    { path: '/skills-kb', name: 'skills-kb', component: () => import('@/views/SkillAndKbView.vue') },
  ],
});

export default router;
