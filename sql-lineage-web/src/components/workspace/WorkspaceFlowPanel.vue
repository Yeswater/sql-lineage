<template>
  <div class="flow-panel">
    <div class="flow-panel__head">
      <span class="flow-panel__title">流程跟踪</span>
      <el-button v-if="taskId" text size="small" @click="refresh">刷新</el-button>
    </div>
    <div v-loading="loading" class="flow-panel__body">
      <el-empty v-if="!taskId" description="提交分析后在此跟踪任务进度" :image-size="56" />
      <template v-else>
        <div class="flow-panel__task">
          <span class="flow-panel__task-label">Task</span>
          <code>{{ shortTaskId(taskId) }}</code>
        </div>
        <el-timeline v-if="nodes.length">
          <el-timeline-item
            v-for="node in nodes"
            :key="node.id || node.nodeName"
            :type="timelineType(node.status)"
            :timestamp="node.updatedAt || node.createdAt || ''"
          >
            <div class="flow-node">
              <span class="flow-node__name">{{ node.nodeName || node.name }}</span>
              <el-tag size="small" :type="statusTagType(node.status)">{{ node.status || 'UNKNOWN' }}</el-tag>
            </div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无流程节点" :image-size="48" />
        <router-link :to="{ path: '/flow-tracking', query: { taskId } }">
          <el-button size="small" style="margin-top: 8px">查看完整流程</el-button>
        </router-link>
        <el-button
          v-if="hasFailedNode"
          size="small"
          type="warning"
          style="margin-top: 8px; margin-left: 8px"
          @click="emit('diagnose-task', taskId)"
        >
          AI 诊断
        </el-button>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onBeforeUnmount, computed } from 'vue'
import { getFlowNodes } from '../../api/system'

const props = defineProps({
  taskId: { type: String, default: null }
})

const emit = defineEmits(['diagnose-task'])

const loading = ref(false)
const nodes = ref([])
let pollTimer = null

const hasFailedNode = computed(() =>
  nodes.value.some(n => ['ERROR', 'FAILED'].includes(String(n.status || '').toUpperCase()))
)

function shortTaskId(id) {
  if (!id) return '-'
  return id.length > 12 ? `${id.slice(0, 12)}…` : id
}

function timelineType(status) {
  const s = (status || '').toUpperCase()
  if (s === 'SUCCESS' || s === 'COMPLETED') return 'success'
  if (s === 'ERROR' || s === 'FAILED') return 'danger'
  if (s === 'RUNNING' || s === 'IN_PROGRESS') return 'primary'
  return 'info'
}

function statusTagType(status) {
  const s = (status || '').toUpperCase()
  if (s === 'SUCCESS' || s === 'COMPLETED') return 'success'
  if (s === 'ERROR' || s === 'FAILED') return 'danger'
  if (s === 'RUNNING' || s === 'IN_PROGRESS') return 'warning'
  return 'info'
}

async function refresh() {
  if (!props.taskId) {
    nodes.value = []
    return
  }
  loading.value = true
  try {
    const res = await getFlowNodes({ taskId: props.taskId })
    nodes.value = Array.isArray(res) ? res : res?.records || res?.nodes || []
  } catch {
    nodes.value = []
  } finally {
    loading.value = false
  }
}

function startPoll() {
  stopPoll()
  refresh()
  pollTimer = window.setInterval(refresh, 3000)
}

function stopPoll() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

watch(
  () => props.taskId,
  id => {
    if (id) {
      startPoll()
    } else {
      stopPoll()
      nodes.value = []
    }
  },
  { immediate: true }
)

onBeforeUnmount(stopPoll)
</script>

<style scoped>
.flow-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.flow-panel__head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);
}

.flow-panel__title {
  font-size: 13px;
  font-weight: 600;
}

.flow-panel__body {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 12px;
}

.flow-panel__task {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  font-size: 12px;
}

.flow-panel__task-label {
  color: var(--el-text-color-secondary);
}

.flow-node {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.flow-node__name {
  font-size: 13px;
  font-weight: 500;
}
</style>
