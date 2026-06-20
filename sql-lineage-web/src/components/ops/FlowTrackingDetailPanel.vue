<template>
  <div v-loading="loading" class="flow-detail-panel">
    <div v-if="!subTaskId" class="detail-empty">
      <el-empty description="请从左侧选择一条 SQL 子任务" :image-size="72" />
    </div>

    <template v-else>
      <div class="context-bar">
        <div class="context-main">
          <span class="context-title">{{ contextTitle }}</span>
          <el-tag v-if="effectiveSubStatus" :type="subStatusTag(effectiveSubStatus)" size="small">
            {{ subTaskStatusLabel(effectiveSubStatus) }}
          </el-tag>
        </div>
        <div class="context-actions">
          <el-button size="small" link type="primary" @click="copyText(subTaskId, '已复制子任务 ID')">
            复制 ID
          </el-button>
          <el-button v-if="subTaskSql" size="small" link type="primary" @click="copyText(subTaskSql, '已复制 SQL')">
            复制 SQL
          </el-button>
          <el-button size="small" :loading="loading" @click="loadFlowData(true)">
            <el-icon><Refresh /></el-icon> 刷新流程
          </el-button>
        </div>
      </div>

      <el-collapse v-if="subTaskSql" class="sql-collapse">
        <el-collapse-item name="sql">
          <template #title>
            <span class="sql-collapse-title">SQL 摘要</span>
          </template>
          <pre class="sql-block">{{ subTaskSql }}</pre>
        </el-collapse-item>
      </el-collapse>

      <div class="legend-row">
        <el-tooltip content="当前路径（实线）" placement="top">
          <span class="legend-chip"><i class="line active" /> 路径</span>
        </el-tooltip>
        <el-tooltip content="完成" placement="top">
          <span class="legend-chip"><i class="dot completed" /> 完成</span>
        </el-tooltip>
        <el-tooltip content="跳过" placement="top">
          <span class="legend-chip"><i class="dot skipped" /> 跳过</span>
        </el-tooltip>
        <span class="legend-hint">{{ selectedNode ? '拖动分隔条调整流程图与日志高度' : '点击节点查看日志' }}</span>
      </div>

      <div class="graph-log-area">
        <VerticalSplitPane
          v-if="selectedNode"
          class="graph-log-split"
          :default-ratio="0.62"
          :min-top="160"
          :min-bottom="140"
          storage-key="flow-tracking-detail-split"
        >
          <template #top>
            <div class="graph-area">
              <StateGraphFlowCanvas
                :nodes="graphLayout.nodes"
                :edges="graphLayout.edges"
                :selected-node-name="selectedNode?.nodeName || ''"
                @node-select="onNodeSelect"
              />
            </div>
          </template>
          <template #bottom>
            <div class="log-panel">
              <div class="log-panel-header">
                <strong>{{ selectedNode.label }}</strong>
                <el-tag :type="nodeStatusTag(selectedNode.nodeStatus)" size="small">
                  {{ nodeStatusLabel(selectedNode.nodeStatus) }}
                </el-tag>
                <el-tag :type="selectedNode.onActivePath ? 'success' : 'info'" size="small" effect="plain">
                  {{ selectedNode.onActivePath ? '执行路径' : '未执行' }}
                </el-tag>
                <el-button class="log-close" text size="small" @click="selectedNode = null">收起</el-button>
              </div>
              <div class="log-panel-body">
                <el-descriptions :column="3" border size="small" class="log-meta">
                  <el-descriptions-item label="节点">{{ selectedNode.nodeName }}</el-descriptions-item>
                  <el-descriptions-item label="开始">{{ formatTime(selectedNode.startedAt) || '-' }}</el-descriptions-item>
                  <el-descriptions-item label="完成">{{ formatTime(selectedNode.completedAt) || '-' }}</el-descriptions-item>
                  <el-descriptions-item v-if="selectedNode.durationMs" label="耗时" :span="3">
                    {{ formatDuration(selectedNode.durationMs) }}
                  </el-descriptions-item>
                </el-descriptions>
                <div class="log-scroll">
                  <div v-if="selectedNode.inputData" class="log-block">
                    <div class="log-label">输入</div>
                    <pre class="log-content">{{ selectedNode.inputData }}</pre>
                  </div>
                  <div v-if="selectedNode.outputData" class="log-block">
                    <div class="log-label">输出</div>
                    <pre class="log-content">{{ selectedNode.outputData }}</pre>
                  </div>
                  <el-alert
                    v-if="selectedNode.errorMessage"
                    :title="selectedNode.errorMessage"
                    type="error"
                    :closable="false"
                    show-icon
                  />
                  <div v-if="!hasNodeLog(selectedNode)" class="log-empty-inline">该节点暂无执行日志</div>
                </div>
              </div>
            </div>
          </template>
        </VerticalSplitPane>

        <template v-else>
          <div class="graph-area graph-area--solo">
            <StateGraphFlowCanvas
              :nodes="graphLayout.nodes"
              :edges="graphLayout.edges"
              :selected-node-name="''"
              @node-select="onNodeSelect"
            />
          </div>
          <div class="log-hint-bar">点击上方流程图节点查看执行日志</div>
        </template>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getFlowNodes } from '../../api/system'
import { formatTime } from '../../shared/utils'
import StateGraphFlowCanvas from './StateGraphFlowCanvas.vue'
import VerticalSplitPane from '../layout/VerticalSplitPane.vue'
import { buildVueFlowGraph } from '../../shared/stateGraphNodes'

const props = defineProps({
  batchTaskId: { type: String, default: '' },
  batchTaskName: { type: String, default: '' },
  subTaskId: { type: String, default: '' },
  analysisId: { type: [Number, String], default: null },
  subTaskSql: { type: String, default: '' },
  subTaskStatus: { type: String, default: '' },
  subTaskIndex: { type: [Number, String], default: null }
})

const loading = ref(false)
const rawFlowNodes = ref([])
const selectedNode = ref(null)

const graphLayout = computed(() => buildVueFlowGraph(rawFlowNodes.value))

const contextTitle = computed(() => {
  const name = props.batchTaskName || '批次任务'
  const index = props.subTaskIndex != null && props.subTaskIndex !== ''
    ? `#${props.subTaskIndex}`
    : ''
  return [name, index].filter(Boolean).join(' · ')
})

const effectiveSubStatus = computed(() => {
  if (props.subTaskStatus === 'FAILED') return 'FAILED'
  const end = graphLayout.value.nodes.find(n => n.id === '__end__')
  const endStatus = end?.data?.nodeStatus
  if (endStatus === 'COMPLETED' || endStatus === 'SKIPPED') return 'COMPLETED'
  if (graphLayout.value.nodes.some(n => n.data?.nodeStatus === 'FAILED')) return 'FAILED'
  if (graphLayout.value.nodes.some(n => n.data?.nodeStatus === 'RUNNING')) return 'RUNNING'
  const persist = graphLayout.value.nodes.find(n => n.id === 'persist_result')
  if (persist?.data?.nodeStatus === 'COMPLETED') return 'COMPLETED'
  if (props.subTaskStatus) return props.subTaskStatus
  return ''
})

async function loadFlowData(showLoading = true) {
  if (!props.subTaskId && !props.analysisId) return
  if (showLoading) loading.value = true
  try {
    if (props.analysisId) {
      rawFlowNodes.value = await getFlowNodes({ analysisId: props.analysisId }) || []
    } else if (props.subTaskId) {
      rawFlowNodes.value = await getFlowNodes({ taskId: props.subTaskId }) || []
    } else {
      rawFlowNodes.value = []
    }
    autoSelectRunningNode()
  } catch {
    if (showLoading) {
      rawFlowNodes.value = []
      selectedNode.value = null
    }
  } finally {
    if (showLoading) loading.value = false
  }
}

function autoSelectRunningNode() {
  const running = graphLayout.value.nodes.find(n => n.data?.nodeStatus === 'RUNNING')
  if (running) {
    selectedNode.value = { ...running.data, nodeName: running.id }
    return
  }
  selectedNode.value = null
}

function syncSelectedNode() {
  if (!selectedNode.value) return
  const hit = graphLayout.value.nodes.find(n => n.id === selectedNode.value.nodeName)
  selectedNode.value = hit ? { ...hit.data, nodeName: hit.id } : null
}

function onNodeSelect(data) {
  selectedNode.value = data ? { ...data } : null
}

function hasNodeLog(node) {
  return !!(node?.inputData || node?.outputData || node?.errorMessage)
}

async function copyText(text, successMsg) {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success(successMsg)
  } catch {
    ElMessage.error('复制失败')
  }
}

watch(
  () => [props.subTaskId, props.analysisId],
  async ([subId, analysisId]) => {
    selectedNode.value = null
    if (!subId && !analysisId) {
      rawFlowNodes.value = []
      return
    }
    await loadFlowData(true)
  },
  { immediate: true }
)

watch(graphLayout, () => syncSelectedNode())

function subStatusTag(s) {
  return { COMPLETED: 'success', FAILED: 'danger', SKIPPED: 'info', RUNNING: 'primary' }[s] || 'info'
}
function subTaskStatusLabel(s) {
  return { COMPLETED: '已完成', FAILED: '失败', SKIPPED: '已跳过', RUNNING: '执行中' }[s] || s
}
function nodeStatusTag(s) {
  return { COMPLETED: 'success', RUNNING: 'primary', FAILED: 'danger', SKIPPED: 'warning', PENDING: 'info' }[s] || 'info'
}
function nodeStatusLabel(s) {
  return { COMPLETED: '完成', RUNNING: '运行中', FAILED: '失败', SKIPPED: '跳过', PENDING: '待执行' }[s] || s
}
function formatDuration(ms) {
  if (!ms) return ''
  if (ms < 1000) return `${ms}ms`
  return `${(ms / 1000).toFixed(1)}s`
}

defineExpose({ reload: () => loadFlowData(true) })
</script>

<style scoped>
.flow-detail-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  gap: 8px;
}

.detail-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.context-bar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-shrink: 0;
  padding: 8px 10px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-light);
}

.context-main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.context-title {
  font-size: 13px;
  font-weight: 600;
  word-break: break-all;
}

.context-actions {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  gap: 4px;
}

.sql-collapse {
  flex-shrink: 0;
  border: none;
}

.sql-collapse :deep(.el-collapse-item__header) {
  height: 32px;
  line-height: 32px;
  font-size: 12px;
  border-bottom: none;
}

.sql-collapse-title {
  color: var(--el-text-color-secondary);
}

.sql-block {
  margin: 0;
  padding: 8px 10px;
  max-height: 120px;
  overflow: auto;
  font-size: 12px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
  background: var(--el-fill-color-light);
  border-radius: 6px;
}

.legend-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.legend-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.legend-chip .line {
  display: inline-block;
  width: 20px;
  height: 0;
  border-top: 2px solid #606266;
}

.legend-chip .dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 2px;
  border: 1.5px solid;
}

.legend-chip .dot.completed {
  background: #f0f9eb;
  border-color: #67c23a;
}

.legend-chip .dot.skipped {
  background: #fdf6ec;
  border-color: #e6a23c;
}

.legend-hint {
  margin-left: auto;
  color: var(--el-text-color-placeholder);
}

.graph-log-area {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.graph-log-split {
  flex: 1;
  min-height: 0;
}

.graph-area {
  height: 100%;
  min-height: 0;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  overflow: hidden;
}

.graph-area--solo {
  flex: 1;
  min-height: 280px;
}

.log-hint-bar {
  flex-shrink: 0;
  padding: 6px 10px;
  font-size: 12px;
  color: var(--el-text-color-placeholder);
  text-align: center;
  border: 1px dashed var(--el-border-color-lighter);
  border-radius: 6px;
}

.log-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  overflow: hidden;
  background: var(--el-fill-color-blank);
}

.log-panel-header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  flex-shrink: 0;
  background: var(--el-fill-color-light);
  border-bottom: 1px solid var(--el-border-color-lighter);
}

.log-close {
  margin-left: auto;
}

.log-panel-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.log-meta {
  flex-shrink: 0;
  margin: 8px 8px 0;
}

.log-meta :deep(.el-descriptions__body) {
  background: var(--el-fill-color-blank);
}

.log-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 8px;
}

.log-block {
  margin-bottom: 8px;
}

.log-label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 4px;
}

.log-content {
  margin: 0;
  padding: 8px;
  background: var(--el-fill-color-light);
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}

.log-empty-inline {
  padding: 8px 0;
  text-align: center;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
