<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    title="StateGraph 流程详情"
    width="900px"
    top="4vh"
    destroy-on-close
  >
    <div v-loading="loading">
      <el-descriptions v-if="task" :column="4" border size="small" style="margin-bottom: 16px">
        <el-descriptions-item label="任务 ID">{{ task.taskId }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="taskStatusTag(task.taskStatus)" size="small">{{ taskStatusLabel(task.taskStatus) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="进度">{{ task.successCount }}/{{ task.totalCount }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ formatTime(task.createdAt) }}</el-descriptions-item>
      </el-descriptions>

      <!-- StateGraph 点线图 -->
      <div v-if="sortedNodes.length" class="flow-graph-wrap">
        <svg :width="graphWidth" :height="graphHeight" class="flow-graph-svg">
          <defs>
            <marker id="arrowhead" markerWidth="8" markerHeight="6" refX="8" refY="3" orient="auto">
              <polygon points="0 0, 8 3, 0 6" fill="#909399" />
            </marker>
          </defs>
          <g v-for="(node, index) in sortedNodes" :key="node.id">
            <line
              v-if="index < sortedNodes.length - 1"
              :x1="nodeX(index) + nodeWidth"
              :y1="graphHeight / 2"
              :x2="nodeX(index + 1)"
              :y2="graphHeight / 2"
              stroke="#909399"
              stroke-width="2"
              marker-end="url(#arrowhead)"
            />
            <rect
              :x="nodeX(index)"
              :y="graphHeight / 2 - 28"
              :width="nodeWidth"
              height="56"
              rx="8"
              :fill="nodeFill(node.nodeStatus)"
              :stroke="nodeStroke(node.nodeStatus)"
              stroke-width="2"
            />
            <text
              :x="nodeX(index) + nodeWidth / 2"
              :y="graphHeight / 2 - 6"
              text-anchor="middle"
              class="node-label"
            >{{ nodeLabel(node.nodeName) }}</text>
            <text
              :x="nodeX(index) + nodeWidth / 2"
              :y="graphHeight / 2 + 14"
              text-anchor="middle"
              class="node-status"
            >{{ nodeStatusLabel(node.nodeStatus) }}</text>
          </g>
        </svg>
      </div>
      <el-empty v-else-if="!loading" description="暂无流程节点" />

      <!-- 节点明细时间线 -->
      <el-timeline v-if="sortedNodes.length" style="margin-top: 20px">
        <el-timeline-item
          v-for="node in sortedNodes"
          :key="'tl-' + node.id"
          :timestamp="formatTime(node.completedAt || node.startedAt)"
          :type="timelineType(node.nodeStatus)"
        >
          <div class="timeline-node">
            <strong>{{ nodeLabel(node.nodeName) }}</strong>
            <el-tag :type="nodeStatusTag(node.nodeStatus)" size="small" style="margin-left: 8px">
              {{ nodeStatusLabel(node.nodeStatus) }}
            </el-tag>
            <span v-if="node.durationMs" class="duration">{{ formatDuration(node.durationMs) }}</span>
            <div v-if="node.errorMessage" class="node-error">{{ node.errorMessage }}</div>
          </div>
        </el-timeline-item>
      </el-timeline>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { getTaskDetail, getFlowNodes } from '../../api/system'
import { formatTime } from '../../shared/utils'

const props = defineProps({
  visible: { type: Boolean, default: false },
  taskId: { type: String, default: '' }
})
defineEmits(['update:visible'])

const loading = ref(false)
const task = ref(null)
const flowNodes = ref([])

const nodeWidth = 108
const nodeGap = 36
const graphHeight = 120

const sortedNodes = computed(() =>
  [...flowNodes.value].sort((a, b) => (a.nodeOrder || 0) - (b.nodeOrder || 0))
)

const graphWidth = computed(() => {
  const n = sortedNodes.value.length
  if (n === 0) return 400
  return n * nodeWidth + (n - 1) * nodeGap + 40
})

function nodeX(index) {
  return 20 + index * (nodeWidth + nodeGap)
}

watch(() => [props.visible, props.taskId], async ([vis, id]) => {
  if (!vis || !id) return
  loading.value = true
  task.value = null
  flowNodes.value = []
  try {
    const [taskRes, nodesRes] = await Promise.all([
      getTaskDetail(id),
      getFlowNodes({ taskId: id })
    ])
    task.value = taskRes?.task || taskRes
    flowNodes.value = nodesRes || []
  } catch {
    task.value = null
    flowNodes.value = []
  } finally {
    loading.value = false
  }
}, { immediate: true })

function nodeLabel(name) {
  const map = {
    normalize_sql: '规范化',
    check_duplicate: '去重',
    extract_tables: '提取表',
    build_context: '上下文',
    parser_analyze: '解析器',
    ai_analyze: 'AI分析',
    parse_response: '解析响应',
    fusion_result: '融合',
    persist_result: '持久化'
  }
  return map[name] || name
}

function nodeFill(status) {
  const map = { COMPLETED: '#f0f9eb', RUNNING: '#ecf5ff', FAILED: '#fef0f0', SKIPPED: '#fdf6ec', PENDING: '#f4f4f5' }
  return map[status] || '#f4f4f5'
}

function nodeStroke(status) {
  const map = { COMPLETED: '#67c23a', RUNNING: '#409eff', FAILED: '#f56c6c', SKIPPED: '#e6a23c', PENDING: '#909399' }
  return map[status] || '#909399'
}

function nodeStatusTag(s) {
  return { COMPLETED: 'success', RUNNING: 'primary', FAILED: 'danger', SKIPPED: 'warning', PENDING: 'info' }[s] || 'info'
}
function nodeStatusLabel(s) {
  return { COMPLETED: '完成', RUNNING: '运行中', FAILED: '失败', SKIPPED: '跳过', PENDING: '待执行' }[s] || s
}
function taskStatusTag(s) {
  return { COMPLETED: 'success', RUNNING: 'warning', FAILED: 'danger', PENDING: 'info' }[s] || 'info'
}
function taskStatusLabel(s) {
  return { COMPLETED: '已完成', RUNNING: '运行中', FAILED: '失败', PENDING: '待处理' }[s] || s
}
function timelineType(s) {
  return { COMPLETED: 'primary', FAILED: 'danger', SKIPPED: 'warning', RUNNING: 'warning' }[s] || 'info'
}
function formatDuration(ms) {
  if (!ms) return ''
  if (ms < 1000) return ms + 'ms'
  return (ms / 1000).toFixed(1) + 's'
}
</script>

<style scoped>
.flow-graph-wrap {
  overflow-x: auto;
  padding: 8px 0;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
}
.flow-graph-svg { display: block; min-width: 100%; }
.node-label { font-size: 11px; fill: var(--el-text-color-primary); }
.node-status { font-size: 10px; fill: var(--el-text-color-secondary); }
.timeline-node { font-size: 13px; }
.duration { margin-left: 8px; font-size: 12px; color: #909399; }
.node-error { margin-top: 4px; color: #f56c6c; font-size: 12px; }
</style>
