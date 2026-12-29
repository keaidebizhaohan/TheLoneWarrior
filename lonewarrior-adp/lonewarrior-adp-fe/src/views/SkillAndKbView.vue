<template>
  <div class="page-card">
    <a-tabs v-model:activeKey="activeTab">
      <!-- Tab 1：知识库文档管理 & 五模式检索实验台 -->
      <a-tab-pane key="lightrag" tab="LightRAG 知识库与五模式检索">
        <a-row :gutter="18">
          <a-col :xs="24" :lg="13">
            <div style="display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 12px">
              <div>
                <h3 style="margin: 0; font-size: 16px; font-weight: 700">知识库文档与 LightRAG 索引管理</h3>
                <div style="font-size: 12px; color: #64748b">
                  支持手工录入或直传本地 <code>.md / .txt / .csv / .json</code> 文档自动入库并构建共享知识图谱
                </div>
              </div>
              <a-space wrap size="small">
                <a-button size="small" @click="loadLightRagWorkspaces">刷新工作区</a-button>
                <a-button size="small" type="primary" ghost @click="openFileUploadModal">
                  ↑ 上传本地文档
                </a-button>
                <a-button type="primary" size="small" @click="openDocModal()">+ 手工新增文档</a-button>
              </a-space>
            </div>

            <div
              style="
                background: #f8fafc;
                border: 1px solid #e2e8f0;
                border-radius: 10px;
                padding: 10px 12px;
                margin-bottom: 14px;
              "
            >
              <div style="font-size: 12px; font-weight: 600; color: #334155; margin-bottom: 6px">
                共享存储已激活的 LightRAG 图谱工作区 ({{ workspaces.length }}) —— 点击可直达拓扑图谱画布：
              </div>
              <div v-if="workspaces.length === 0" style="font-size: 12px; color: #94a3b8">
                暂无已建图的 LightRAG 工作区，请在下方选择知识库点击「同步构建 LightRAG 图谱」
              </div>
              <div v-else style="display: flex; flex-wrap: wrap; gap: 8px">
                <a-tag
                  v-for="ws in workspaces"
                  :key="ws.workspace"
                  color="success"
                  style="cursor: pointer"
                  @click="jumpToGraphExplorer(ws.kb_code)"
                >
                  🕸 {{ ws.kb_code }} ({{ (ws.storage_files || []).length }} 索引文件 · 点击看图谱)
                </a-tag>
              </div>
            </div>

            <div style="display: flex; flex-wrap: wrap; gap: 8px; align-items: center; margin-bottom: 12px">
              <a-select
                v-model:value="syncTargetKb"
                placeholder="选择要建图的 kbCode"
                style="width: 195px"
                size="small"
              >
                <a-select-option v-for="code in distinctKbCodes" :key="code" :value="code">
                  知识库: {{ code }}
                </a-select-option>
              </a-select>
              <a-select
                v-model:value="selectedModelCode"
                placeholder="抽取模型(留空用内置确定性抽取器)"
                allowClear
                style="width: 225px"
                size="small"
              >
                <a-select-option v-for="m in models" :key="m.modelCode" :value="m.modelCode">
                  {{ m.name }} ({{ m.modelCode }})
                </a-select-option>
              </a-select>
              <a-button type="primary" ghost size="small" :loading="syncing" @click="syncToLightRag">
                同步构建 LightRAG 图谱
              </a-button>
            </div>

            <a-table
              :dataSource="docs"
              :columns="docColumns"
              rowKey="id"
              size="small"
              :pagination="{ pageSize: 6 }"
            >
              <template #bodyCell="{ column, record }">
                <template v-if="column.key === 'kbCode'">
                  <a-tag color="geekblue">{{ record.kbCode }}</a-tag>
                </template>
                <template v-else-if="column.key === 'preview'">
                  <span style="font-size: 12px; color: #475569">
                    {{ (record.content || '').slice(0, 60) }}{{ (record.content || '').length > 60 ? '...' : '' }}
                  </span>
                </template>
                <template v-else-if="column.key === 'actions'">
                  <a-popconfirm title="确认删除该文档？" @confirm="removeDoc(record.id)">
                    <a-button size="small" type="link" danger>删除</a-button>
                  </a-popconfirm>
                </template>
              </template>
            </a-table>
          </a-col>

          <a-col :xs="24" :lg="11">
            <div
              style="
                background: #f8fafc;
                border: 1px solid #e2e8f0;
                border-radius: 12px;
                padding: 16px;
                height: 100%;
              "
            >
              <h3 style="margin: 0 0 6px; font-size: 16px; font-weight: 700">LightRAG 五模式知识图谱检索实验台</h3>
              <div style="font-size: 12px; color: #64748b; margin-bottom: 14px">
                实时验证 <code>naive</code> / <code>local</code> / <code>global</code> / <code>hybrid</code> /
                <code>mix</code> 多模式图谱与向量召回；Agent 绑定知识库后会自动获得同名检索工具
              </div>

              <a-form layout="vertical">
                <a-row :gutter="10">
                  <a-col :span="13">
                    <a-form-item label="目标知识库 (留空则检索全部已建图库)">
                      <a-select v-model:value="queryForm.kbCodes" mode="multiple" placeholder="全部已建图知识库">
                        <a-select-option v-for="code in distinctKbCodes" :key="code" :value="code">
                          {{ code }}
                        </a-select-option>
                      </a-select>
                    </a-form-item>
                  </a-col>
                  <a-col :span="11">
                    <a-form-item label="LightRAG 检索模式 (Mode)">
                      <a-select v-model:value="queryForm.mode">
                        <a-select-option value="hybrid">hybrid (局部实体 + 全局关系)</a-select-option>
                        <a-select-option value="mix">mix (知识图谱 + 向量分块融合)</a-select-option>
                        <a-select-option value="local">local (局部实体细节检索)</a-select-option>
                        <a-select-option value="global">global (全局关系脉络检索)</a-select-option>
                        <a-select-option value="naive">naive (纯向量切片检索)</a-select-option>
                      </a-select>
                    </a-form-item>
                  </a-col>
                </a-row>

                <a-form-item label="检索问题 (Query)">
                  <a-textarea
                    v-model:value="queryForm.query"
                    :rows="2"
                    placeholder="输入跨实体关联问题测试 LightRAG 图谱召回能力..."
                  />
                </a-form-item>

                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px">
                  <a-checkbox v-model:checked="queryForm.onlyNeedContext">
                    仅返回原始图谱与文本块上下文
                  </a-checkbox>
                  <a-button type="primary" :loading="querying" @click="executeLightRagQuery">
                    执行 LightRAG 检索
                  </a-button>
                </div>
              </a-form>

              <div v-if="ragResult" style="margin-top: 10px">
                <div style="display: flex; justify-content: space-between; font-size: 12px; color: #64748b; margin-bottom: 6px">
                  <span>检索输出：</span>
                  <a-tag color="blue">处理节点: {{ ragHitNode }}</a-tag>
                </div>
                <div
                  class="markdown-body"
                  style="
                    background: #fff;
                    border: 1px solid #e2e8f0;
                    border-radius: 10px;
                    padding: 12px;
                    max-height: 300px;
                    overflow-y: auto;
                    font-size: 13px;
                    white-space: pre-wrap;
                  "
                >{{ ragResult }}</div>
              </div>
            </div>
          </a-col>
        </a-row>
      </a-tab-pane>

      <!-- Tab 2：交互式 LightRAG 知识图谱可视化拓扑画布 -->
      <a-tab-pane key="graph_explorer" tab="知识图谱可视化拓扑 (Graph Explorer)">
        <div style="display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 14px">
          <a-space wrap>
            <span style="font-weight: 600; font-size: 13px">选择知识图谱工作区：</span>
            <a-select
              v-model:value="graphKbCode"
              style="width: 210px"
              placeholder="选择已建图的 kbCode"
              @change="loadGraphTopology"
            >
              <a-select-option v-for="code in distinctKbCodes" :key="code" :value="code">
                {{ code }}
              </a-select-option>
            </a-select>
            <a-input
              v-model:value="graphSearchText"
              placeholder="搜索定位实体节点..."
              allowClear
              style="width: 200px"
            />
            <a-button type="primary" ghost :loading="graphLoading" @click="loadGraphTopology">
              刷新图谱拓扑
            </a-button>
          </a-space>

          <a-space size="small">
            <a-tag color="blue">实体总数: {{ graphSnapshot.total_nodes }}</a-tag>
            <a-tag color="purple">关系总数: {{ graphSnapshot.total_edges }}</a-tag>
            <a-button-group size="small">
              <a-button @click="graphZoom = Math.max(0.6, Math.round((graphZoom - 0.15) * 100) / 100)">-</a-button>
              <a-button @click="graphZoom = 1">{{ Math.round(graphZoom * 100) }}%</a-button>
              <a-button @click="graphZoom = Math.min(1.6, Math.round((graphZoom + 0.15) * 100) / 100)">+</a-button>
            </a-button-group>
          </a-space>
        </div>

        <a-row :gutter="16">
          <a-col :xs="24" :lg="16">
            <div
              style="
                background: radial-gradient(circle at 50% 50%, #0f172a 0%, #0b1120 100%);
                border-radius: 14px;
                height: 510px;
                overflow: auto;
                position: relative;
                border: 1px solid #1e293b;
              "
            >
              <div
                v-if="graphSnapshot.nodes.length === 0"
                style="
                  height: 100%;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  color: #94a3b8;
                  font-size: 13.5px;
                "
              >
                该知识库尚未构建 LightRAG 图谱索引，请先在左侧 Tab 点击「同步构建 LightRAG 图谱」
              </div>

              <svg
                v-else
                :width="860 * graphZoom"
                :height="500 * graphZoom"
                viewBox="0 0 860 500"
                style="display: block; margin: 0 auto"
              >
                <!-- 关系连线 -->
                <g>
                  <line
                    v-for="(edge, idx) in positionedGraph.edges"
                    :key="idx"
                    :x1="edge.x1"
                    :y1="edge.y1"
                    :x2="edge.x2"
                    :y2="edge.y2"
                    :stroke="isEdgeHighlighted(edge) ? '#38bdf8' : 'rgba(148, 163, 184, 0.25)'"
                    :stroke-width="isEdgeHighlighted(edge) ? 2.4 : 1.1"
                  />
                </g>

                <!-- 实体节点 -->
                <g
                  v-for="node in positionedGraph.nodes"
                  :key="node.entity_id"
                  style="cursor: pointer"
                  @click="selectedEntityId = node.entity_id"
                >
                  <circle
                    :cx="node.x"
                    :cy="node.y"
                    :r="node.radius"
                    :fill="entityTypeColor(node.entity_type)"
                    :stroke="
                      selectedEntityId === node.entity_id
                        ? '#ffffff'
                        : isSearchMatched(node.entity_id)
                          ? '#facc15'
                          : 'rgba(255,255,255,0.28)'
                    "
                    :stroke-width="selectedEntityId === node.entity_id || isSearchMatched(node.entity_id) ? 3.2 : 1.2"
                    :opacity="isNodeDimmed(node.entity_id) ? 0.3 : 0.95"
                  />
                  <text
                    :x="node.x"
                    :y="node.y + node.radius + 13"
                    text-anchor="middle"
                    fill="#e2e8f0"
                    font-size="11"
                    :opacity="isNodeDimmed(node.entity_id) ? 0.35 : 1"
                  >
                    {{ node.entity_id.length > 16 ? node.entity_id.slice(0, 15) + '…' : node.entity_id }}
                  </text>
                </g>
              </svg>
            </div>
          </a-col>

          <a-col :xs="24" :lg="8">
            <div
              style="
                background: #f8fafc;
                border: 1px solid #e2e8f0;
                border-radius: 14px;
                padding: 16px;
                height: 510px;
                overflow-y: auto;
              "
            >
              <template v-if="selectedEntity">
                <div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 8px">
                  <h3 style="margin: 0; font-size: 16px; font-weight: 700; color: #0f172a">
                    {{ selectedEntity.entity_id }}
                  </h3>
                  <a-tag color="blue">{{ selectedEntity.entity_type }}</a-tag>
                </div>
                <div style="font-size: 12px; color: #64748b; margin: 6px 0 12px">
                  关联度数: <strong>{{ selectedEntity.degree }}</strong>
                  <span v-if="selectedEntity.source_title"> · 来源: {{ selectedEntity.source_title }}</span>
                </div>

                <div
                  style="
                    background: #ffffff;
                    border: 1px solid #e2e8f0;
                    border-radius: 10px;
                    padding: 10px 12px;
                    font-size: 12.5px;
                    color: #334155;
                    margin-bottom: 14px;
                    line-height: 1.6;
                  "
                >
                  {{ selectedEntity.description || '暂无实体语义描述' }}
                </div>

                <div style="font-weight: 700; font-size: 13px; margin-bottom: 8px; color: #0f172a">
                  一跳关联关系 ({{ selectedEntityEdges.length }})
                </div>
                <div
                  v-for="(rel, rIdx) in selectedEntityEdges"
                  :key="rIdx"
                  style="
                    background: #ffffff;
                    border: 1px solid #e2e8f0;
                    border-radius: 8px;
                    padding: 8px 10px;
                    margin-bottom: 8px;
                    font-size: 12px;
                  "
                >
                  <div style="font-weight: 600; color: #1d4ed8">
                    {{ rel.source }} ⇄ {{ rel.target }}
                  </div>
                  <div v-if="rel.keywords" style="color: #0891b2; font-size: 11.5px; margin-top: 2px">
                    关键词: {{ rel.keywords }}
                  </div>
                  <div style="color: #475569; margin-top: 3px">{{ rel.description }}</div>
                </div>
              </template>
              <a-empty v-else description="点击左侧画布中的任意实体节点查看属性与一跳关联边" />
            </div>
          </a-col>
        </a-row>
      </a-tab-pane>

      <!-- Tab 3：可复用技能包中心 -->
      <a-tab-pane key="skills" tab="技能包中心 (Skill Packages &amp; SKILL.md)">
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px">
          <div>
            <h3 style="margin: 0; font-size: 16px; font-weight: 700">可复用 Agent 技能包 (SKILL.md 指令集与脚本规范)</h3>
            <div style="font-size: 12px; color: #64748b">
              挂载技能包后，智能体运行时会自动注入标准化领域 SOP，并可在隔离沙箱内只读引用公共 <code>/skills</code> 资源
            </div>
          </div>
          <a-space>
            <a-button @click="openZipModal">+ 上传 Skill ZIP 包</a-button>
            <a-button type="primary" @click="openSkillDrawer()">+ 新建技能包</a-button>
          </a-space>
        </div>

        <a-row :gutter="[16, 16]">
          <a-col v-for="sk in skills" :key="sk.skillCode" :xs="24" :md="12" :lg="8">
            <a-card class="lw-hover-card" style="height: 100%">
              <template #title>
                <div style="display: flex; justify-content: space-between; align-items: center">
                  <span>{{ sk.name }}</span>
                  <a-tag color="cyan">{{ sk.skillCode }}</a-tag>
                </div>
              </template>
              <p style="font-size: 13px; color: #475569; min-height: 40px">{{ sk.description || '暂无技能说明' }}</p>
              <pre
                style="
                  background: #f8fafc;
                  border: 1px solid #e2e8f0;
                  border-radius: 6px;
                  padding: 8px;
                  font-size: 11px;
                  max-height: 100px;
                  overflow: hidden;
                "
              >{{ (sk.skillMarkdown || '').slice(0, 180) }}</pre>
              <div style="display: flex; justify-content: flex-end; gap: 8px; margin-top: 10px">
                <a-button size="small" @click="openSkillDrawer(sk)">查看 / 编辑 SKILL.md</a-button>
                <a-popconfirm title="确认删除该技能包？" @confirm="removeSkill(sk.skillCode)">
                  <a-button size="small" danger>删除</a-button>
                </a-popconfirm>
              </div>
            </a-card>
          </a-col>
        </a-row>
      </a-tab-pane>
    </a-tabs>

    <!-- 手工新增知识库文档弹窗 -->
    <a-modal v-model:open="docModalOpen" title="新增知识库文档" width="600px" @ok="saveDoc">
      <a-form layout="vertical">
        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="所属知识库编码 (kbCode)" required>
              <a-input v-model:value="docForm.kbCode" placeholder="例如 arch-spec" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="文档标题" required>
              <a-input v-model:value="docForm.title" placeholder="例如 分布式无状态沙箱设计规范" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item label="标签 (可选)">
          <a-input v-model:value="docForm.tags" placeholder="架构,沙箱,LightRAG" />
        </a-form-item>
        <a-form-item label="文档正文内容 (将用于 LightRAG 切片与实体关系图谱抽取)" required>
          <a-textarea v-model:value="docForm.content" :rows="8" />
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 本地文档文件直传解析入库弹窗 -->
    <a-modal
      v-model:open="fileUploadModalOpen"
      title="上传本地文档自动解析入库 (.md / .txt / .csv / .json)"
      :confirmLoading="fileUploading"
      okText="上传并入库"
      @ok="submitKnowledgeFileUpload"
    >
      <a-form layout="vertical">
        <a-form-item label="目标知识库编码 (kbCode)" required>
          <a-input v-model:value="uploadDocForm.kbCode" placeholder="例如 arch-spec" />
        </a-form-item>
        <a-form-item label="文档标签 (可选)">
          <a-input v-model:value="uploadDocForm.tags" placeholder="上传文档,LightRAG" />
        </a-form-item>
        <a-form-item label="选择本地 UTF-8 文本类文件" required>
          <a-upload
            :before-upload="selectKnowledgeFile"
            :maxCount="1"
            accept=".md,.markdown,.txt,.csv,.json,.yaml,.yml,.log"
            :fileList="uploadDocFileList"
            @remove="onRemoveKnowledgeFile"
          >
            <a-button>选择本地文件 (.md / .txt / .csv / .json)</a-button>
          </a-upload>
        </a-form-item>
        <a-checkbox v-model:checked="uploadDocForm.autoIndex">
          入库后立即同步构建 LightRAG 知识图谱索引
        </a-checkbox>
        <a-form-item v-if="uploadDocForm.autoIndex" label="建图实体关系抽取模型" style="margin-top: 10px">
          <a-select v-model:value="uploadDocForm.modelCode" allowClear placeholder="留空使用内置确定性抽取器">
            <a-select-option v-for="m in models" :key="m.modelCode" :value="m.modelCode">
              {{ m.name }} ({{ m.modelCode }})
            </a-select-option>
          </a-select>
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 上传 Skill ZIP 弹窗 -->
    <a-modal
      v-model:open="zipModalOpen"
      title="上传 Skill ZIP 压缩包并物化到共享存储"
      :confirmLoading="zipUploading"
      okText="安全校验并导入"
      @ok="submitSkillZip"
    >
      <div style="font-size: 12px; color: #64748b; margin-bottom: 12px">
        引擎将在共享存储 <code>/skills/&lt;skillCode&gt;/</code> 执行 Zip Slip 与符号链接安全校验后自动提取
        <code>SKILL.md</code> 与目录树。
      </div>
      <a-form layout="vertical">
        <a-form-item label="技能唯一编码 (skillCode)" required>
          <a-input v-model:value="zipForm.skillCode" placeholder="如 report-builder-skill" />
        </a-form-item>
        <a-form-item label="展示名称">
          <a-input v-model:value="zipForm.name" placeholder="如 自动化报表生成技能" />
        </a-form-item>
        <a-form-item label="简述">
          <a-input v-model:value="zipForm.description" />
        </a-form-item>
        <a-form-item label="选择 .zip 技能包" required>
          <a-upload
            :before-upload="selectZipFile"
            :maxCount="1"
            accept=".zip"
            :fileList="zipFileList"
            @remove="onRemoveZipFile"
          >
            <a-button>选择本地 ZIP 文件</a-button>
          </a-upload>
        </a-form-item>
      </a-form>
    </a-modal>

    <a-drawer v-model:open="skillDrawerOpen" title="编辑技能包 (SKILL.md)" width="680">
      <a-form layout="vertical">
        <a-row :gutter="12">
          <a-col :span="12">
            <a-form-item label="技能编码 (skillCode)" required>
              <a-input v-model:value="skillForm.skillCode" placeholder="如 clean-python-skill" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="技能名称" required>
              <a-input v-model:value="skillForm.name" placeholder="如 Python 极简编码与报表生成规范" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item label="技能简述">
          <a-input v-model:value="skillForm.description" />
        </a-form-item>
        <a-form-item label="SKILL.md 完整指令正文 (支持 Markdown)" required>
          <a-textarea
            v-model:value="skillForm.skillMarkdown"
            :rows="12"
            style="font-family: monospace; font-size: 12px"
          />
        </a-form-item>
        <a-form-item label="文件目录树 JSON (fileTreeJson)">
          <a-textarea v-model:value="skillForm.fileTreeJson" :rows="3" style="font-family: monospace; font-size: 12px" />
        </a-form-item>
        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <a-button @click="skillDrawerOpen = false">取消</a-button>
          <a-button type="primary" @click="saveSkill">保存技能包</a-button>
        </div>
      </a-form>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { message } from 'ant-design-vue';
import {
  http,
  type KnowledgeDocItem,
  type LightRagGraphEdge,
  type LightRagGraphNode,
  type LightRagGraphSnapshot,
  type LightRagOperatePayload,
  type LlmModelItem,
  type MultiResp,
  type SingleResp,
  type SkillPackageItem,
} from '@/api/client';
import { usePlatformStore } from '@/stores/platform';

interface PositionedNode extends LightRagGraphNode {
  x: number;
  y: number;
  radius: number;
}

interface PositionedEdge extends LightRagGraphEdge {
  x1: number;
  y1: number;
  x2: number;
  y2: number;
}

const store = usePlatformStore();
const activeTab = ref('lightrag');

const docs = ref<KnowledgeDocItem[]>([]);
const skills = ref<SkillPackageItem[]>([]);
const models = ref<LlmModelItem[]>([]);
const workspaces = ref<Array<{ kb_code: string; workspace: string; storage_files: string[] }>>([]);

const syncTargetKb = ref<string>('');
const selectedModelCode = ref<string | undefined>(undefined);
const syncing = ref(false);
const querying = ref(false);
const ragResult = ref('');
const ragHitNode = ref('-');

// 知识图谱拓扑状态
const graphKbCode = ref<string>('');
const graphLoading = ref(false);
const graphZoom = ref(1);
const graphSearchText = ref('');
const selectedEntityId = ref<string>('');
const graphSnapshot = reactive<LightRagGraphSnapshot>({
  space_id: 'default',
  kb_code: '',
  total_nodes: 0,
  total_edges: 0,
  nodes: [],
  edges: [],
  node_id: '-',
});

// 本地文件直传状态
const fileUploadModalOpen = ref(false);
const fileUploading = ref(false);
const uploadDocFileList = ref<any[]>([]);
const selectedKnowledgeRawFile = ref<File | null>(null);
const uploadDocForm = reactive({
  kbCode: 'arch-spec',
  tags: '上传文档',
  autoIndex: true,
  modelCode: undefined as string | undefined,
});

const docModalOpen = ref(false);
const skillDrawerOpen = ref(false);
const zipModalOpen = ref(false);
const zipUploading = ref(false);
const zipFileList = ref<any[]>([]);
const selectedZipRawFile = ref<File | null>(null);
const zipForm = reactive({ skillCode: '', name: '', description: '' });

const docColumns = [
  { title: '知识库 (kbCode)', key: 'kbCode', width: 145 },
  { title: '文档标题', dataIndex: 'title', key: 'title', width: 185 },
  { title: '内容摘要', key: 'preview' },
  { title: '操作', key: 'actions', width: 75 },
];

const docForm = reactive<KnowledgeDocItem>({
  spaceId: 'default',
  kbCode: 'arch-spec',
  title: '',
  content: '',
  tags: '',
});

const queryForm = reactive<LightRagOperatePayload>({
  spaceId: 'default',
  kbCodes: [],
  query: 'LoneWarrior 平台的无状态架构和沙箱隔离是如何设计的？',
  mode: 'hybrid',
  onlyNeedContext: false,
});

const skillForm = reactive<SkillPackageItem>({
  spaceId: 'default',
  skillCode: '',
  name: '',
  description: '',
  skillMarkdown: '',
  fileTreeJson: '["SKILL.md", "skill.json"]',
  published: true,
});

const distinctKbCodes = computed(() => {
  const set = new Set<string>();
  for (const d of docs.value) {
    if (d.kbCode) set.add(d.kbCode);
  }
  for (const ws of workspaces.value) {
    if (ws.kb_code) set.add(ws.kb_code);
  }
  return Array.from(set);
});

// 将度数排序后的图谱节点按同心双环径向布局，避免重叠并突出核心枢纽实体
const positionedGraph = computed(() => {
  const rawNodes = graphSnapshot.nodes || [];
  const cx = 430;
  const cy = 245;
  const posMap: Record<string, PositionedNode> = {};
  const placedNodes: PositionedNode[] = [];

  if (rawNodes.length > 0) {
    const innerCount = Math.min(8, Math.max(1, Math.ceil(rawNodes.length * 0.28)));
    const innerSlice = rawNodes.slice(0, innerCount);
    const outerSlice = rawNodes.slice(innerCount);

    innerSlice.forEach((n, idx) => {
      const angle = innerSlice.length === 1 ? 0 : (2 * Math.PI * idx) / innerSlice.length - Math.PI / 2;
      const rOrbit = innerSlice.length === 1 ? 0 : 95;
      const item: PositionedNode = {
        ...n,
        x: cx + rOrbit * Math.cos(angle),
        y: cy + rOrbit * Math.sin(angle),
        radius: Math.min(20, 10 + n.degree * 1.3),
      };
      posMap[n.entity_id] = item;
      placedNodes.push(item);
    });

    outerSlice.forEach((n, idx) => {
      const ringIdx = idx % 2;
      const rOrbit = ringIdx === 0 ? 185 : 215;
      const angle = (2 * Math.PI * idx) / Math.max(1, outerSlice.length) - Math.PI / 3;
      const item: PositionedNode = {
        ...n,
        x: cx + (rOrbit + 35) * Math.cos(angle),
        y: cy + (rOrbit - 15) * Math.sin(angle),
        radius: Math.min(16, 8 + n.degree),
      };
      posMap[n.entity_id] = item;
      placedNodes.push(item);
    });
  }

  const placedEdges: PositionedEdge[] = [];
  for (const e of graphSnapshot.edges || []) {
    const s = posMap[e.source];
    const t = posMap[e.target];
    if (s && t) {
      placedEdges.push({ ...e, x1: s.x, y1: s.y, x2: t.x, y2: t.y });
    }
  }
  return { nodes: placedNodes, edges: placedEdges };
});

const selectedEntity = computed(
  () => graphSnapshot.nodes.find((n) => n.entity_id === selectedEntityId.value) || null,
);

const selectedEntityEdges = computed(() => {
  if (!selectedEntityId.value) return [];
  return (graphSnapshot.edges || []).filter(
    (e) => e.source === selectedEntityId.value || e.target === selectedEntityId.value,
  );
});

const connectedNeighborSet = computed(() => {
  const set = new Set<string>();
  if (!selectedEntityId.value) return set;
  set.add(selectedEntityId.value);
  for (const e of selectedEntityEdges.value) {
    set.add(e.source);
    set.add(e.target);
  }
  return set;
});

function entityTypeColor(rawType: string): string {
  const t = (rawType || '').toLowerCase();
  if (t.includes('artifact') || t.includes('tech') || t.includes('system')) return '#3b82f6';
  if (t.includes('data') || t.includes('event')) return '#06b6d4';
  if (t.includes('org') || t.includes('location')) return '#10b981';
  if (t.includes('person') || t.includes('role')) return '#f59e0b';
  return '#8b5cf6';
}

function isEdgeHighlighted(edge: LightRagGraphEdge): boolean {
  if (!selectedEntityId.value) return false;
  return edge.source === selectedEntityId.value || edge.target === selectedEntityId.value;
}

function isSearchMatched(entityId: string): boolean {
  const kw = graphSearchText.value.trim().toLowerCase();
  if (!kw) return false;
  return entityId.toLowerCase().includes(kw);
}

function isNodeDimmed(entityId: string): boolean {
  if (!selectedEntityId.value) return false;
  return !connectedNeighborSet.value.has(entityId);
}

async function jumpToGraphExplorer(kbCode: string): Promise<void> {
  graphKbCode.value = kbCode;
  activeTab.value = 'graph_explorer';
  await loadGraphTopology();
}

async function loadGraphTopology(): Promise<void> {
  const targetKb = graphKbCode.value || syncTargetKb.value || distinctKbCodes.value[0];
  if (!targetKb) return;
  graphKbCode.value = targetKb;
  graphLoading.value = true;
  try {
    const res = await http.get<SingleResp<{ lightRagGraph: LightRagGraphSnapshot }>>('/runtimes/lightrag/graph', {
      params: { spaceId: store.currentSpaceId, kbCode: targetKb, maxNodes: 80 },
    });
    const snap = res.data.data?.lightRagGraph;
    if (snap) {
      Object.assign(graphSnapshot, snap);
      selectedEntityId.value = snap.nodes?.[0]?.entity_id || '';
    }
  } finally {
    graphLoading.value = false;
  }
}

async function loadAll(): Promise<void> {
  const [docRes, skillRes, modelRes] = await Promise.all([
    http.get<MultiResp<KnowledgeDocItem>>('/knowledge-docs', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<SkillPackageItem>>('/skills', { params: { spaceId: store.currentSpaceId } }),
    http.get<MultiResp<LlmModelItem>>('/models', { params: { spaceId: store.currentSpaceId } }),
  ]);
  docs.value = docRes.data.data || [];
  skills.value = skillRes.data.data || [];
  models.value = modelRes.data.data || [];
  await loadLightRagWorkspaces();
  if (!syncTargetKb.value && distinctKbCodes.value.length > 0) {
    syncTargetKb.value = distinctKbCodes.value[0];
  }
  if (!graphKbCode.value && distinctKbCodes.value.length > 0) {
    graphKbCode.value = workspaces.value[0]?.kb_code || distinctKbCodes.value[0];
    await loadGraphTopology();
  }
}

async function loadLightRagWorkspaces(): Promise<void> {
  try {
    const res = await http.get<SingleResp<{ lightRagWorkspaces: Array<any> }>>('/runtimes/lightrag/workspaces', {
      params: { spaceId: store.currentSpaceId },
    });
    workspaces.value = res.data.data?.lightRagWorkspaces || [];
  } catch {
    workspaces.value = [];
  }
}

function openDocModal(): void {
  Object.assign(docForm, {
    spaceId: store.currentSpaceId,
    kbCode: syncTargetKb.value || 'arch-spec',
    title: '',
    content: '',
    tags: 'LightRAG,Graph',
  });
  docModalOpen.value = true;
}

function openFileUploadModal(): void {
  uploadDocForm.kbCode = syncTargetKb.value || 'arch-spec';
  uploadDocForm.tags = '文件导入';
  uploadDocForm.autoIndex = true;
  uploadDocForm.modelCode = selectedModelCode.value;
  selectedKnowledgeRawFile.value = null;
  uploadDocFileList.value = [];
  fileUploadModalOpen.value = true;
}

function selectKnowledgeFile(file: File): boolean {
  selectedKnowledgeRawFile.value = file;
  uploadDocFileList.value = [{ uid: file.name, name: file.name, status: 'done' }];
  return false;
}

function onRemoveKnowledgeFile(): void {
  selectedKnowledgeRawFile.value = null;
  uploadDocFileList.value = [];
}

async function submitKnowledgeFileUpload(): Promise<void> {
  if (!uploadDocForm.kbCode.trim() || !selectedKnowledgeRawFile.value) {
    message.warning('请填写知识库编码并选择要上传的文档');
    return;
  }
  const fd = new FormData();
  fd.append('spaceId', store.currentSpaceId);
  fd.append('kbCode', uploadDocForm.kbCode.trim());
  fd.append('tags', uploadDocForm.tags);
  fd.append('autoIndex', String(uploadDocForm.autoIndex));
  if (uploadDocForm.modelCode) {
    fd.append('modelCode', uploadDocForm.modelCode);
  }
  fd.append('file', selectedKnowledgeRawFile.value);

  fileUploading.value = true;
  try {
    await http.post('/runtimes/knowledge-docs/upload', fd);
    message.success(
      uploadDocForm.autoIndex ? '文档已解析入库并完成 LightRAG 知识图谱构建' : '文档已成功解析入库',
    );
    fileUploadModalOpen.value = false;
    syncTargetKb.value = uploadDocForm.kbCode.trim();
    graphKbCode.value = uploadDocForm.kbCode.trim();
    await loadAll();
    if (uploadDocForm.autoIndex) {
      await loadGraphTopology();
    }
  } finally {
    fileUploading.value = false;
  }
}

async function saveDoc(): Promise<void> {
  if (!docForm.kbCode || !docForm.title || !docForm.content) {
    message.warning('请完整填写知识库编码、文档标题与正文内容');
    return;
  }
  docForm.spaceId = store.currentSpaceId;
  await http.post('/knowledge-docs', docForm);
  message.success('知识文档已保存，可点击「同步构建 LightRAG 图谱」入库建图');
  docModalOpen.value = false;
  syncTargetKb.value = docForm.kbCode;
  await loadAll();
}

async function removeDoc(id?: number): Promise<void> {
  if (!id) return;
  await http.delete(`/knowledge-docs/${id}`);
  message.success('已删除文档');
  await loadAll();
}

async function syncToLightRag(): Promise<void> {
  if (!syncTargetKb.value) {
    message.warning('请先创建文档并选择目标知识库编码');
    return;
  }
  syncing.value = true;
  try {
    const res = await http.post<SingleResp<{ engineNodeId: string; lightRagAnswer: string }>>(
      '/runtimes/lightrag/index',
      {
        spaceId: store.currentSpaceId,
        kbCode: syncTargetKb.value,
        modelCode: selectedModelCode.value,
      },
    );
    ragResult.value = res.data.data?.lightRagAnswer || '建图完成';
    ragHitNode.value = res.data.data?.engineNodeId || '-';
    message.success(ragResult.value);
    await loadLightRagWorkspaces();
    graphKbCode.value = syncTargetKb.value;
    await loadGraphTopology();
  } catch (err: any) {
    message.error(`建图失败: ${err?.response?.data?.errMessage || err?.message || String(err)}`);
  } finally {
    syncing.value = false;
  }
}

async function executeLightRagQuery(): Promise<void> {
  if (!queryForm.query?.trim()) {
    message.warning('请输入检索问题');
    return;
  }
  querying.value = true;
  try {
    const payload: LightRagOperatePayload = {
      spaceId: store.currentSpaceId,
      kbCodes: queryForm.kbCodes,
      query: queryForm.query,
      mode: queryForm.mode,
      onlyNeedContext: queryForm.onlyNeedContext,
      modelCode: selectedModelCode.value,
    };
    const res = await http.post<SingleResp<{ engineNodeId: string; lightRagAnswer: string }>>(
      '/runtimes/lightrag/query',
      payload,
    );
    ragResult.value = res.data.data?.lightRagAnswer || '';
    ragHitNode.value = res.data.data?.engineNodeId || '-';
  } catch (err: any) {
    ragResult.value = `检索失败: ${err?.response?.data?.errMessage || err?.message || String(err)}`;
  } finally {
    querying.value = false;
  }
}

function openSkillDrawer(item?: SkillPackageItem): void {
  if (item) {
    Object.assign(skillForm, item);
  } else {
    Object.assign(skillForm, {
      id: undefined,
      spaceId: store.currentSpaceId,
      skillCode: '',
      name: '',
      description: '',
      skillMarkdown:
        '# 技能 SOP 指令\n\n- 优先通过内置沙箱工具读写 `/workspace` 文件。\n- 交付技能包时调用 `sandbox_pack_skill_zip` 生成归档。',
      fileTreeJson: '["SKILL.md", "skill.json"]',
      published: true,
    });
  }
  skillDrawerOpen.value = true;
}

async function saveSkill(): Promise<void> {
  if (!skillForm.skillCode || !skillForm.name || !skillForm.skillMarkdown) {
    message.warning('请填写技能编码、名称和 SKILL.md 内容');
    return;
  }
  skillForm.spaceId = store.currentSpaceId;
  await http.post('/skills', skillForm);
  message.success('技能包已保存');
  skillDrawerOpen.value = false;
  await loadAll();
}

async function removeSkill(skillCode: string): Promise<void> {
  await http.delete(`/skills/${skillCode}`);
  message.success('技能包已删除');
  await loadAll();
}

function openZipModal(): void {
  zipForm.skillCode = '';
  zipForm.name = '';
  zipForm.description = '';
  zipFileList.value = [];
  selectedZipRawFile.value = null;
  zipModalOpen.value = true;
}

function selectZipFile(file: File): boolean {
  selectedZipRawFile.value = file;
  zipFileList.value = [{ uid: file.name, name: file.name, status: 'done' }];
  if (!zipForm.skillCode) {
    zipForm.skillCode = file.name.replace(/\.zip$/i, '').replace(/[^A-Za-z0-9_-]/g, '-');
  }
  if (!zipForm.name) {
    zipForm.name = zipForm.skillCode;
  }
  return false;
}

function onRemoveZipFile(): void {
  selectedZipRawFile.value = null;
  zipFileList.value = [];
}

async function submitSkillZip(): Promise<void> {
  if (!zipForm.skillCode.trim() || !selectedZipRawFile.value) {
    message.warning('请填写技能编码并选择 .zip 文件');
    return;
  }
  const fd = new FormData();
  fd.append('spaceId', store.currentSpaceId);
  fd.append('skillCode', zipForm.skillCode.trim());
  fd.append('name', zipForm.name.trim() || zipForm.skillCode.trim());
  fd.append('description', zipForm.description.trim());
  fd.append('file', selectedZipRawFile.value);

  zipUploading.value = true;
  try {
    await http.post('/runtimes/skills/upload-zip', fd);
    message.success('Skill ZIP 已安全解压物化并注册成功');
    zipModalOpen.value = false;
    await loadAll();
  } finally {
    zipUploading.value = false;
  }
}

watch(() => store.currentSpaceId, loadAll);
onMounted(loadAll);
</script>
