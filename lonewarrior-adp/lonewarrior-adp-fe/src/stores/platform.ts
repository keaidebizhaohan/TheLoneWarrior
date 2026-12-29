import { defineStore } from 'pinia';
import { ref } from 'vue';
import { http, type MultiResp, type SingleResp, type SpaceItem } from '@/api/client';

export const usePlatformStore = defineStore('platform', () => {
  const currentSpaceId = ref<string>('default');
  const currentUserId = ref<string>('admin');
  const spaces = ref<SpaceItem[]>([]);

  const engineStatus = ref<string>('CHECKING');
  const engineNodeId = ref<string>('-');
  const sandboxMode = ref<string>('-');

  async function loadSpaces(): Promise<void> {
    const res = await http.get<MultiResp<SpaceItem>>('/spaces');
    spaces.value = res.data.data || [];
    if (spaces.value.length > 0 && !spaces.value.some((s) => s.spaceCode === currentSpaceId.value)) {
      currentSpaceId.value = spaces.value[0].spaceCode;
    }
  }

  async function refreshEngineHealth(stickySessionId?: string): Promise<void> {
    try {
      const res = await http.get<SingleResp<{ engineNodeId: string; engineStatus: string; sandboxMode: string }>>(
        '/runtimes/health',
        { params: { sessionId: stickySessionId || 'probe_portal' } },
      );
      engineStatus.value = res.data.data?.engineStatus || 'DOWN';
      engineNodeId.value = res.data.data?.engineNodeId || 'unreachable';
      sandboxMode.value = res.data.data?.sandboxMode || '-';
    } catch {
      engineStatus.value = 'DOWN';
      engineNodeId.value = 'unreachable';
    }
  }

  return {
    currentSpaceId,
    currentUserId,
    spaces,
    engineStatus,
    engineNodeId,
    sandboxMode,
    loadSpaces,
    refreshEngineHealth,
  };
});
