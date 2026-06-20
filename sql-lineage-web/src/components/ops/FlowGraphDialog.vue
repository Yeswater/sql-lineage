<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    width="min(92%, 1280px)"
    top="4vh"
    destroy-on-close
    class="flow-graph-dialog"
    append-to-body
  >
    <template #header>
      <div class="dialog-header">
        <span class="dialog-title">{{ dialogTitle }}</span>
        <div class="header-actions">
          <el-button size="small" :loading="loading" @click="loadFlowData(true)">
            <el-icon><Refresh /></el-icon> 刷新流程
          </el-button>
        </div>
      </div>
    </template>

    <div v-loading="loading" class="dialog-body">
      <!-- 上：流程图 -->
      <section class="flow-top">
        <div class="path-legend">
          <span class="legend-item"><i class="line active" /> 当前路径（实线）</span>
          <span class="legend-item"><i class="line inactive" /> 未走分支（虚线）</span>
          <span class="legend-item"><i class="dot completed" /> 完成</span>
          <span class="legend-item"><i class="dot skipped" /> 跳过</span>
          <span class="legend-item"><i class="dot pending" /> 待执行</span>
          <span class="legend-hint">点击节点查看下方日志</span>
        </div>
        <div class="flow-graph-wrap">
          <StateGraphFlowCanvas
            v-if="visible"
            :nodes="graphLayout.nodes"
            :edges="graphLayout.edges"
            :selected-node-name="selectedNode?.nodeName || ''"
            @node-select="onNodeSelect"
          />
        </div>
      </section>

      <!-- 下：任务信息 | 节点日志 -->
      <section class="flow-bottom">
        <div class="task-info-panel">
          <div class="panel-title">任务信息</div>
          <el-descriptions :column="2" border size="small" class="task-summary">
            <el-descriptions-item label="批次任务" :span="2">
              <span class="mono-text">{{ task?.taskId || taskId || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="子任务" :span="2">
              <span class="mono-text">{{ subTaskLabel || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="批次状态">
              <el-tag v-if="task" :type="taskStatusTag(task.taskStatus)" size="small">
                {{ taskStatusLabel(task.taskStatus) }}
              </el-tag>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="子任务状态">
              <el-tag v-if="effectiveSubStatus" :type="subStatusTag(effectiveSubStatus)" size="small">
                {{ subTaskStatusLabel(effectiveSubStatus) }}
              </el-tag>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="SQL 预览" :span="2">
              <SqlPreviewCell v-if="subTaskSql" :sql="subTaskSql" :max-len="96" />
              <span v-else class="text-muted">-</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="node-log-panel">
          <div class="node-log-header">
            <template v-if="selectedNode">
              <strong>{{ selectedNode.label }}</strong>
              <el-tag :type="nodeStatusTag(selectedNode.nodeStatus)" size="small">
                {{ nodeStatusLabel(selectedNode.nodeStatus) }}
              </el-tag>
              <el-tag :type="selectedNode.onActivePath ? 'success' : 'info'" size="small" effect="plain">
                {{ selectedNode.onActivePath ? '执行路径' : '未执行' }}
              </el-tag>
            </template>
            <span v-else class="log-placeholder-title">节点日志</span>
          </div>

          <div class="node-log-body">
            <template v-if="selectedNode">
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
                <div v-if="!hasNodeLog(selectedNode)" class="log-empty-inline">
                  该节点暂无执行日志
                </div>
              </div>
            </template>
            <div v-else class="log-empty">
              <el-icon :size="32" color="#c0c4cc"><InfoFilled /></el-icon>
              <p>点击上方流程图节点查看执行日志</p>
            </div>
          </div>
        </div>
      </section>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { Refresh, InfoFilled } from '@element-plus/icons-vue'
import { getTaskDetail, getFlowNodes } from '../../api/system'
import { formatTime } from '../../shared/utils'
import SqlPreviewCell from '../common/SqlPreviewCell.vue'
import StateGraphFlowCanvas from './StateGraphFlowCanvas.vue'
import { buildVueFlowGraph } from '../../shared/stateGraphNodes'

const props = defineProps({
  visible: { type: Boolean, default: false },
  taskId: { type: String, default: '' },
  subTaskId: { type: String, default: '' },
  analysisId: { type: [Number, String], default: null },
  subTaskSql: { type: String, default: '' },
  subTaskStatus: { type: String, default: '' },
  subTaskIndex: { type: [Number, String], default: null }
})
defineEmits(['update:visible'])

const loading = ref(false)
const task = ref(null)
const rawFlowNodes = ref([])
const selectedNode = ref(null)

const graphLayout = computed(() => buildVueFlowGraph(rawFlowNodes.value))

const dialogTitle = computed(() =>
  props.subTaskId ? '子任务 StateGraph 流程详情' : 'StateGraph 流程详情'
)

const subTaskLabel = computed(() => {
  if (props.subTaskIndex != null && props.subTaskIndex !== '') {
    return `#${props.subTaskIndex} · ${props.subTaskId || ''}`
  }
  return props.subTaskId || ''
})

const effectiveSubStatus = computed(() => {
  if (props.subTaskStatus === 'FAILED') return 'FAILED'
  const end = graphLayout.value.nodes.find((n) => n.id === '__end__')
  const endStatus = end?.data?.nodeStatus
  if (endStatus === 'COMPLETED' || endStatus === 'SKIPPED') return 'COMPLETED'
  if (graphLayout.value.nodes.some((n) => n.data?.nodeStatus === 'FAILED')) return 'FAILED'
  if (graphLayout.value.nodes.some((n) => n.data?.nodeStatus === 'RUNNING')) return 'RUNNING'
  const persist = graphLayout.value.nodes.find((n) => n.id === 'persist_result')
  if (persist?.data?.nodeStatus === 'COMPLETED') return 'COMPLETED'
  if (props.subTaskStatus) return props.subTaskStatus
  return ''
})

async function loadFlowData(showLoading = true) {
  if (!props.visible) return
  if (showLoading) loading.value = true
  try {
    const batchTaskId = props.taskId || (props.subTaskId ? props.subTaskId.split('#')[0] : '')
    if (batchTaskId) {
      const taskRes = await getTaskDetail(batchTaskId)
      task.value = taskRes?.task || taskRes
    }
    if (props.analysisId) {
      rawFlowNodes.value = await getFlowNodes({ analysisId: props.analysisId }) || []
    } else if (props.subTaskId) {
      rawFlowNodes.value = await getFlowNodes({ taskId: props.subTaskId }) || []
    } else if (props.taskId) {
      rawFlowNodes.value = await getFlowNodes({ taskId: props.taskId }) || []
    }
    syncSelectedNode()
  } catch {
    if (showLoading) {
      task.value = null
      rawFlowNodes.value = []
      selectedNode.value = null
    }
  } finally {
    if (showLoading) loading.value = false
  }
}

function syncSelectedNode() {
  if (!selectedNode.value) return
  const hit = graphLayout.value.nodes.find((n) => n.id === selectedNode.value.nodeName)
  selectedNode.value = hit ? { ...hit.data, nodeName: hit.id } : null
}

function onNodeSelect(data) {
  selectedNode.value = data ? { ...data } : null
}

function hasNodeLog(node) {
  return !!(node?.inputData || node?.outputData || node?.errorMessage)
}

watch(
  () => [props.visible, props.taskId, props.subTaskId, props.analysisId],
  async ([vis]) => {
    if (!vis) {
      selectedNode.value = null
      return
    }
    await loadFlowData(true)
  },
  { immediate: true }
)

/** 连线样式由 Vue Flow step 边渲染，状态色仅在节点上体现 */
function nodeStatusTag(s) {
  return { COMPLETED: 'success', RUNNING: 'primary', FAILED: 'danger', SKIPPED: 'warning', PENDING: 'info' }[s] || 'info'
}
function subStatusTag(s) {
  return { COMPLETED: 'success', FAILED: 'danger', SKIPPED: 'info', RUNNING: 'primary' }[s] || 'info'
}
function subTaskStatusLabel(s) {
  return { COMPLETED: '已完成', FAILED: '失败', SKIPPED: '已跳过', RUNNING: '执行中' }[s] || s
}
function nodeStatusLabel(s) {
  return { COMPLETED: '完成', RUNNING: '运行中', FAILED: '失败', SKIPPED: '跳过', PENDING: '待执行' }[s] || s
}
function taskStatusTag(s) {
  const map = {
    COMPLETED: 'success',
    COMPLETED_WITH_ERRORS: 'warning',
    RUNNING: 'warning',
    FAILED: 'danger',
    PENDING: 'info'
  }
  return map[s] || 'info'
}
function taskStatusLabel(s) {
  const map = {
    COMPLETED: '已完成',
    COMPLETED_WITH_ERRORS: '已完成(有失败)',
    RUNNING: '运行中',
    FAILED: '失败',
    PENDING: '待处理'
  }
  return map[s] || s
}
function formatDuration(ms) {
  if (!ms) return ''
  if (ms < 1000) return ms + 'ms'
  return (ms / 1000).toFixed(1) + 's'
}
</script>

<style scoped>
.flow-graph-dialog :deep(.el-dialog) {
  max-width: calc(100vw - 260px);
  margin-bottom: 0;
  display: flex;
  flex-direction: column;
}
.flow-graph-dialog :deep(.el-dialog__header) {
  flex-shrink: 0;
  padding-bottom: 12px;
}
.flow-graph-dialog :deep(.el-dialog__body) {
  flex: 1;
  min-height: 0;
  padding: 0 20px 20px;
  overflow: hidden;
}

.dialog-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-right: 28px;
}
.dialog-title {
  font-size: 16px;
  font-weight: 600;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.dialog-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
  height: min(72vh, 680px);
  min-height: 480px;
}

/* 上：流程图 ~58% */
.flow-top {
  flex: 1.2;
  min-height: 260px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.path-legend {
  display: flex;
  gap: 12px;
  margin-bottom: 8px;
  font-size: 12px;
  color: #909399;
  flex-shrink: 0;
}
.legend-item { display: inline-flex; align-items: center; gap: 6px; }
.legend-item .line {
  display: inline-block;
  width: 28px;
  height: 0;
  border-top-width: 2px;
  border-top-style: solid;
}
.legend-item .line.active { border-color: #606266; }
.legend-item .line.inactive { border-color: #c0c4cc; border-top-style: dashed; }
.legend-item .dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 2px;
  border: 1.5px solid;
}
.legend-item .dot.completed { background: #f0f9eb; border-color: #67c23a; }
.legend-item .dot.skipped { background: #fdf6ec; border-color: #e6a23c; }
.legend-item .dot.pending { background: #f4f4f5; border-color: #c0c4cc; }
.legend-hint { margin-left: auto; color: #a8abb2; }

.flow-graph-wrap {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
}

/* 下：任务信息 + 日志 ~42% */
.flow-bottom {
  flex: 0.85;
  min-height: 200px;
  max-height: 260px;
  display: flex;
  gap: 12px;
  overflow: hidden;
}

.task-info-panel {
  flex: 0.38;
  min-width: 280px;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
  overflow: hidden;
}
.panel-title {
  flex-shrink: 0;
  padding: 8px 12px;
  font-size: 13px;
  font-weight: 600;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-light);
}
.task-summary {
  flex: 1;
  overflow-y: auto;
  margin: 0;
}
.task-summary :deep(.el-descriptions__label) {
  width: 72px;
}
.mono-text {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  word-break: break-all;
}
.text-muted { color: #909399; font-size: 12px; }

.node-log-panel {
  flex: 0.62;
  min-width: 0;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
  overflow: hidden;
}
.node-log-header {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-light);
  min-height: 38px;
}
.log-placeholder-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}
.node-log-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.log-meta {
  flex-shrink: 0;
  margin: 8px 8px 0;
}
.log-meta :deep(.el-descriptions__label) {
  width: 40px;
}
.log-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 8px;
}
.log-block { margin-bottom: 8px; }
.log-label { font-size: 12px; color: #909399; margin-bottom: 4px; }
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
  padding: 12px 0;
  text-align: center;
  font-size: 12px;
  color: #909399;
}
.log-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #909399;
  font-size: 13px;
  text-align: center;
  line-height: 1.6;
}
.log-empty p { margin: 8px 0 0; }
</style>
