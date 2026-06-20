<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <div class="header-left">
          <strong>流程跟踪</strong>
          <el-tag type="info" size="small">一次导入 = 一个任务，每条 SQL = 子任务</el-tag>
        </div>
        <div class="header-right">
          <el-tag v-if="flowTrackingAutoRefresh" type="success" size="small">自动刷新 10s</el-tag>
          <el-button @click="fetchData" :loading="loading">
            <el-icon><Refresh /></el-icon> 刷新
          </el-button>
          <el-input v-model="searchTaskId" placeholder="任务 ID" clearable style="width: 240px" @keyup.enter="fetchData">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
        </div>
      </div>
    </template>

    <TableScrollWrap v-slot="{ tableHeight }">
      <el-table
        :data="tasks"
        v-loading="loading"
        stripe
        row-key="taskId"
        :expand-row-keys="expandedTaskIds"
        :height="tableHeight"
        @expand-change="onExpandChange"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <div v-loading="row._subLoading" class="sub-task-panel">
              <el-table :data="row._subTasks || []" size="small" stripe empty-text="暂无子任务，请确认该任务已执行过 SQL 分析">
                <el-table-column prop="sqlIndex" label="#" width="50">
                  <template #default="{ row: sub }">{{ sub.sqlIndex ?? '-' }}</template>
                </el-table-column>
                <el-table-column label="SQL 预览" min-width="220">
                  <template #default="{ row: sub }">
                    <SqlPreviewCell :sql="sub.sqlPreview" :max-len="48" />
                  </template>
                </el-table-column>
                <el-table-column prop="status" label="状态" width="90">
                  <template #default="{ row: sub }">
                    <el-tag :type="subStatusType(sub.status)" size="small">{{ sub.status }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column prop="confidence" label="置信度" width="100" show-overflow-tooltip />
                <el-table-column prop="flowNodeCount" label="流程节点" width="90" align="center" />
                <el-table-column label="操作" width="120" fixed="right">
                  <template #default="{ row: sub }">
                    <el-button
                      text
                      size="small"
                      type="primary"
                      @click="openFlowGraph(row.taskId, sub)"
                    >流程详情</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="taskId" label="任务 ID" width="220" show-overflow-tooltip />
        <el-table-column prop="taskName" label="任务名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="进度" width="120">
          <template #default="{ row }">{{ row.successCount || 0 }}/{{ row.totalCount || 0 }}</template>
        </el-table-column>
        <el-table-column prop="taskStatus" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.taskStatus)" size="small">{{ row.taskStatus }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <template #footer>
      <AppPagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :total="total"
        @change="fetchData"
      />
    </template>

    <FlowGraphDialog
      v-model:visible="graphVisible"
      :task-id="selectedBatchTaskId"
      :sub-task-id="selectedSubTask.subTaskId"
      :analysis-id="selectedSubTask.analysisId"
      :sub-task-sql="selectedSubTask.sqlPreview"
      :sub-task-status="selectedSubTask.status"
      :sub-task-index="selectedSubTask.sqlIndex"
    />
  </PageShell>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import { Search, Refresh } from '@element-plus/icons-vue'
import { getRecentTasks } from '../api/system'
import { listSubTasks } from '../api/systemConfig'
import { useNotificationStore } from '../stores/notificationStore'
import { useAnalysisStore } from '../stores/analysisStore'
import FlowGraphDialog from '../components/ops/FlowGraphDialog.vue'
import SqlPreviewCell from '../components/common/SqlPreviewCell.vue'
import AppPagination from '../components/common/AppPagination.vue'
import PageShell from '../components/layout/PageShell.vue'
import TableScrollWrap from '../components/layout/TableScrollWrap.vue'
import { formatTime } from '../shared/utils'
import { DEFAULT_PAGE_SIZE } from '../shared/pagination'

const route = useRoute()
const notificationStore = useNotificationStore()
const analysisStore = useAnalysisStore()
const { importProgressMap, flowNodeUpdateSeq } = storeToRefs(notificationStore)
const { flowTrackingAutoRefresh } = storeToRefs(analysisStore)

const loading = ref(false)
const tasks = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const searchTaskId = ref('')
const graphVisible = ref(false)
const selectedBatchTaskId = ref('')
const selectedSubTask = ref({})
const expandedTaskIds = ref([])
let refreshTimer = null

function statusType(status) {
  return { COMPLETED: 'success', RUNNING: 'warning', FAILED: 'danger', PENDING: 'info' }[status] || 'info'
}

function subStatusType(status) {
  return { COMPLETED: 'success', FAILED: 'danger', SKIPPED: 'info' }[status] || 'info'
}

async function fetchData() {
  loading.value = true
  const expandedBeforeRefresh = [...expandedTaskIds.value]
  try {
    const params = { page: currentPage.value, size: pageSize.value }
    if (searchTaskId.value) params.taskId = searchTaskId.value
    const data = await getRecentTasks(params)
    const records = data?.records || data?.content || []
    tasks.value = records.map(t => ({ ...t, _subTasks: null, _subLoading: false }))
    total.value = data?.total || data?.totalElements || records.length
    expandedTaskIds.value = expandedBeforeRefresh.filter(id =>
      tasks.value.some(t => t.taskId === id)
    )
    await Promise.all(
      tasks.value
        .filter(row => expandedTaskIds.value.includes(row.taskId))
        .map(row => loadSubTasks(row, true))
    )
  } catch {
    tasks.value = []
    total.value = 0
    expandedTaskIds.value = []
  } finally {
    loading.value = false
  }
}

async function loadSubTasks(row, force = false) {
  if (row._subLoading) return
  if (!force && row._subTasks != null) return
  row._subLoading = true
  try {
    row._subTasks = await listSubTasks(row.taskId) || []
  } catch {
    row._subTasks = []
  } finally {
    row._subLoading = false
  }
}

function onExpandChange(row, expandedRows) {
  expandedTaskIds.value = expandedRows.map(r => r.taskId)
  if (expandedRows.some(r => r.taskId === row.taskId)) {
    loadSubTasks(row, true)
  }
}

function openFlowGraph(batchTaskId, sub) {
  selectedBatchTaskId.value = batchTaskId
  selectedSubTask.value = { ...sub }
  graphVisible.value = true
}

function setupRefreshTimer() {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
  if (flowTrackingAutoRefresh.value) {
    refreshTimer = setInterval(() => fetchData(), 10000)
  }
}

onMounted(() => {
  if (route.query.taskId) {
    searchTaskId.value = String(route.query.taskId)
  }
  notificationStore.connectWebSocket()
  fetchData()
  setupRefreshTimer()
})

watch(flowTrackingAutoRefresh, () => setupRefreshTimer())

watch(importProgressMap, () => {
  for (const row of tasks.value) {
    const progress = importProgressMap.value[row.taskId]
    if (!progress) continue
    row.taskStatus = progress.taskStatus
    row.successCount = progress.successCount
    row.failedCount = progress.failedCount
    row.skippedCount = progress.skippedCount
    row.totalCount = progress.totalCount
    if (row._subTasks != null) {
      loadSubTasks(row, true)
    }
  }
}, { deep: true })

watch(flowNodeUpdateSeq, () => {
  const update = notificationStore.lastFlowNodeUpdate
  if (!update?.taskId) return
  const batchId = update.taskId.includes('#') ? update.taskId.split('#')[0] : update.taskId
  const row = tasks.value.find((t) => t.taskId === batchId)
  if (row && row._subTasks != null) {
    loadSubTasks(row, true)
  }
})

onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>

<style scoped>
.header-row { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px; }
.header-left, .header-right { display: flex; align-items: center; gap: 8px; }
.sub-task-panel { padding: 8px 12px 12px 48px; }
</style>
