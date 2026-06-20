<template>
  <el-card shadow="never">
    <template #header>
      <div class="header-row">
        <div class="header-left">
          <strong>SQL 解析流程状态</strong>
          <el-tag v-if="flowTrackingAutoRefresh" type="success" size="small" effect="dark">
            实时刷新中 {{ refreshInterval }}s
          </el-tag>
          <el-tag v-else type="info" size="small">手动刷新</el-tag>
        </div>
        <div class="header-right">
          <el-tag v-if="flowTrackingAutoRefresh" type="success" size="small" effect="dark">
            自动刷新 {{ refreshInterval }}s
          </el-tag>
          <el-button @click="fetchData" :loading="loading">
            <el-icon><Refresh /></el-icon> 刷新
          </el-button>
          <el-input v-model="searchTaskId" placeholder="输入任务 ID 查询" style="width: 280px" clearable @keyup.enter="searchByTaskId">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
        </div>
      </div>
    </template>

    <el-table :data="filteredTasks" v-loading="loading" stripe style="width: 100%">
      <el-table-column prop="taskId" label="任务 ID" width="200" show-overflow-tooltip />
      <el-table-column label="SQL 预览" min-width="220">
        <template #default="{ row }">
          <SqlPreviewCell :sql="row.sqlPreview" :max-len="48" />
        </template>
      </el-table-column>
      <el-table-column prop="tables" label="涉及表数" width="90" align="center" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="180">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="80" fixed="right">
        <template #default="{ row }">
          <el-button text size="small" @click="openFlowGraph(row.taskId)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-row" v-if="total > 0">
      <el-pagination
        v-model:page-size="pageSize"
        v-model:current-page="currentPage"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @size-change="fetchData"
        @current-change="fetchData"
        small
      />
    </div>

    <FlowGraphDialog v-model:visible="graphVisible" :task-id="selectedTaskId" />
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { Search, Refresh } from '@element-plus/icons-vue'
import { getRecentTasks } from '../../api/system'
import { useAnalysisStore } from '../../stores/analysisStore'
import FlowGraphDialog from './FlowGraphDialog.vue'
import SqlPreviewCell from '../common/SqlPreviewCell.vue'
import { formatTime } from '../../shared/utils'

const analysisStore = useAnalysisStore()
const { flowTrackingAutoRefresh } = storeToRefs(analysisStore)

const loading = ref(false)
const tasks = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)
const refreshInterval = ref(10)
const searchTaskId = ref('')
const graphVisible = ref(false)
const selectedTaskId = ref('')
let refreshTimer = null

const filteredTasks = computed(() => {
  if (!searchTaskId.value) return tasks.value
  return tasks.value.filter(t => t.taskId?.includes(searchTaskId.value))
})

function statusType(status) {
  const map = { COMPLETED: 'success', RUNNING: 'warning', FAILED: 'danger', PENDING: 'info' }
  return map[status] || 'info'
}

function mapTaskRow(task) {
  return {
    taskId: task.taskId,
    sqlPreview: task.taskName || task.taskId,
    tables: task.totalCount || 0,
    status: task.taskStatus,
    createdAt: task.createdAt
  }
}

async function fetchData() {
  loading.value = true
  try {
    const data = await getRecentTasks({
      page: currentPage.value,
      size: pageSize.value
    })
    const records = data?.records || data?.content || []
    tasks.value = records.map(mapTaskRow)
    total.value = data?.total || data?.totalElements || tasks.value.length
  } catch {
    tasks.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function searchByTaskId() { fetchData() }

function openFlowGraph(taskId) {
  selectedTaskId.value = taskId
  graphVisible.value = true
}

function setupRefreshTimer() {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
  if (flowTrackingAutoRefresh.value) {
    refreshTimer = setInterval(fetchData, refreshInterval.value * 1000)
  }
}

onMounted(() => {
  fetchData()
  setupRefreshTimer()
})

watch(flowTrackingAutoRefresh, () => setupRefreshTimer())

onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>

<style scoped>
.header-row { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px; }
.header-left, .header-right { display: flex; align-items: center; gap: 8px; }
.pagination-row { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
