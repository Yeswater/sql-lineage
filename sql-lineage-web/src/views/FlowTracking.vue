<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <div class="header-left">
          <strong>流程跟踪</strong>
          <el-tag type="info" size="small">一次导入 = 一个任务，每条 SQL = 子任务</el-tag>
        </div>
        <div class="header-right">
          <el-select v-model="statusFilter" clearable placeholder="状态" size="small" style="width: 130px">
            <el-option label="全部" value="" />
            <el-option label="运行中" value="RUNNING" />
            <el-option label="已完成" value="COMPLETED" />
            <el-option label="有失败" value="COMPLETED_WITH_ERRORS" />
            <el-option label="失败" value="FAILED" />
            <el-option label="待处理" value="PENDING" />
          </el-select>
          <el-tag v-if="flowTrackingAutoRefresh" type="success" size="small">自动刷新 10s</el-tag>
          <el-button size="small" @click="fetchData" :loading="loading">
            <el-icon><Refresh /></el-icon> 刷新
          </el-button>
          <el-input
            v-model="searchTaskId"
            placeholder="任务 ID"
            clearable
            size="small"
            style="width: 200px"
            @keyup.enter="fetchData"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
        </div>
      </div>
    </template>

    <div class="flow-tracking-root">
      <HorizontalSplitPane
        v-if="!isNarrow"
        class="flow-tracking-main-split"
        :default-ratio="0.42"
        storage-key="flow-tracking-main-split"
        :min-left="360"
        :min-right="480"
      >
        <template #left>
          <div class="flow-tracking-left">
            <VerticalSplitPane
              class="left-split-pane"
              :default-ratio="0.5"
              storage-key="flow-tracking-left-split"
            >
              <template #top>
                <TableScrollWrap v-slot="{ tableHeight }" class="batch-table-wrap">
                  <el-table
                    ref="batchTableRef"
                    :data="filteredTasks"
                    v-loading="loading"
                    stripe
                    row-key="taskId"
                    highlight-current-row
                    :height="tableHeight"
                    @row-click="onBatchRowClick"
                  >
              <el-table-column label="任务 ID" width="110">
                <template #default="{ row }">
                  <div class="task-id-cell">
                    <span class="task-id-short" :title="row.taskId">{{ shortTaskId(row.taskId) }}</span>
                    <el-button link type="primary" size="small" @click.stop="copyTaskId(row.taskId)">
                      复制
                    </el-button>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="taskName" label="任务名称" min-width="120" show-overflow-tooltip />
              <el-table-column label="进度" min-width="120">
                <template #default="{ row }">
                  <div class="progress-cell">
                    <el-progress
                      :percentage="progressPercent(row)"
                      :status="progressStatus(row)"
                      :stroke-width="6"
                      :show-text="false"
                    />
                    <span class="progress-text">{{ row.successCount || 0 }}/{{ row.totalCount || 0 }}</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="taskStatus" label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="statusType(row.taskStatus)" size="small">{{ taskStatusLabel(row.taskStatus) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="createdAt" label="创建时间" width="160">
                <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
              </el-table-column>
                  </el-table>
                </TableScrollWrap>
              </template>
              <template #bottom>
                <div class="sub-task-section">
                  <div class="sub-task-section__header">
                    <span class="sub-task-section__title">
                      子任务
                      <template v-if="selectedBatch">· {{ selectedBatch.taskName }}</template>
                    </span>
                  </div>
                  <FlowTrackingSubTaskList
                    :batch-task-id="selectedBatchTaskId"
                    :items="subTasks"
                    :loading="subTasksLoading"
                    :selected-sub-task-id="selectedSubTaskId"
                    @select="onSubTaskSelect"
                  />
                </div>
              </template>
            </VerticalSplitPane>
          </div>
        </template>
        <template #right>
          <div class="flow-tracking-right">
            <FlowTrackingDetailPanel
              :batch-task-id="selectedBatchTaskId"
              :batch-task-name="selectedBatch?.taskName || ''"
              :sub-task-id="selectedSub?.subTaskId || ''"
              :analysis-id="selectedSub?.analysisId"
              :sub-task-sql="selectedSub?.sqlPreview || ''"
              :sub-task-status="selectedSub?.status || ''"
              :sub-task-index="selectedSub?.sqlIndex"
              :sub-task-error="selectedSub?.errorMessage || ''"
            />
          </div>
        </template>
      </HorizontalSplitPane>

      <div v-else class="flow-tracking-split is-narrow">
        <div class="flow-tracking-left">
          <VerticalSplitPane
            class="left-split-pane"
            :default-ratio="0.5"
            storage-key="flow-tracking-left-split"
          >
            <template #top>
              <TableScrollWrap v-slot="{ tableHeight }" class="batch-table-wrap">
                <el-table
                  ref="batchTableRef"
                  :data="filteredTasks"
                  v-loading="loading"
                  stripe
                  row-key="taskId"
                  highlight-current-row
                  :height="tableHeight"
                  @row-click="onBatchRowClick"
                >
                  <el-table-column label="任务 ID" width="110">
                    <template #default="{ row }">
                      <div class="task-id-cell">
                        <span class="task-id-short" :title="row.taskId">{{ shortTaskId(row.taskId) }}</span>
                        <el-button link type="primary" size="small" @click.stop="copyTaskId(row.taskId)">
                          复制
                        </el-button>
                      </div>
                    </template>
                  </el-table-column>
                  <el-table-column prop="taskName" label="任务名称" min-width="120" show-overflow-tooltip />
                  <el-table-column label="进度" min-width="120">
                    <template #default="{ row }">
                      <div class="progress-cell">
                        <el-progress
                          :percentage="progressPercent(row)"
                          :status="progressStatus(row)"
                          :stroke-width="6"
                          :show-text="false"
                        />
                        <span class="progress-text">{{ row.successCount || 0 }}/{{ row.totalCount || 0 }}</span>
                      </div>
                    </template>
                  </el-table-column>
                  <el-table-column prop="taskStatus" label="状态" width="90">
                    <template #default="{ row }">
                      <el-tag :type="statusType(row.taskStatus)" size="small">{{ taskStatusLabel(row.taskStatus) }}</el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column prop="createdAt" label="创建时间" width="160">
                    <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
                  </el-table-column>
                </el-table>
              </TableScrollWrap>
            </template>
            <template #bottom>
              <div class="sub-task-section">
                <div class="sub-task-section__header">
                  <span class="sub-task-section__title">
                    子任务
                    <template v-if="selectedBatch">· {{ selectedBatch.taskName }}</template>
                  </span>
                </div>
                <FlowTrackingSubTaskList
                  :batch-task-id="selectedBatchTaskId"
                  :items="subTasks"
                  :loading="subTasksLoading"
                  :selected-sub-task-id="selectedSubTaskId"
                  @select="onSubTaskSelect"
                />
              </div>
            </template>
          </VerticalSplitPane>
        </div>
      </div>
    </div>

    <template #footer>
      <AppPagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :total="total"
        @change="fetchData"
      />
    </template>

    <el-drawer
      v-model="mobileDrawerVisible"
      :title="drawerTitle"
      direction="rtl"
      size="min(92vw, 720px)"
      destroy-on-close
      class="flow-detail-drawer"
    >
      <FlowTrackingDetailPanel
        v-if="mobileDrawerVisible && selectedSub"
        :batch-task-id="selectedBatchTaskId"
        :batch-task-name="selectedBatch?.taskName || ''"
        :sub-task-id="selectedSub?.subTaskId || ''"
        :analysis-id="selectedSub?.analysisId"
        :sub-task-sql="selectedSub?.sqlPreview || ''"
        :sub-task-status="selectedSub?.status || ''"
        :sub-task-index="selectedSub?.sqlIndex"
        :sub-task-error="selectedSub?.errorMessage || ''"
      />
    </el-drawer>
  </PageShell>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getRecentTasks } from '../api/system'
import { listSubTasks } from '../api/systemConfig'
import { useNotificationStore } from '../stores/notificationStore'
import { useAnalysisStore } from '../stores/analysisStore'
import FlowTrackingSubTaskList from '../components/ops/FlowTrackingSubTaskList.vue'
import FlowTrackingDetailPanel from '../components/ops/FlowTrackingDetailPanel.vue'
import AppPagination from '../components/common/AppPagination.vue'
import PageShell from '../components/layout/PageShell.vue'
import TableScrollWrap from '../components/layout/TableScrollWrap.vue'
import VerticalSplitPane from '../components/layout/VerticalSplitPane.vue'
import HorizontalSplitPane from '../components/layout/HorizontalSplitPane.vue'
import { formatTime } from '../shared/utils'
import { DEFAULT_PAGE_SIZE } from '../shared/pagination'

const NARROW_BREAKPOINT = 1200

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
const statusFilter = ref('')

const selectedBatchTaskId = ref('')
const selectedBatch = ref(null)
const selectedSubTaskId = ref('')
const selectedSub = ref(null)
const subTasks = ref([])
const subTasksLoading = ref(false)

const isNarrow = ref(false)
const mobileDrawerVisible = ref(false)
const batchTableRef = ref(null)

let refreshTimer = null

const filteredTasks = computed(() => {
  let list = tasks.value
  if (statusFilter.value) {
    list = list.filter(t => t.taskStatus === statusFilter.value)
  }
  const keyword = searchTaskId.value?.trim().toLowerCase()
  if (keyword) {
    list = list.filter(t => (t.taskId || '').toLowerCase().includes(keyword))
  }
  return list
})

const drawerTitle = computed(() => {
  if (!selectedSub.value) return '子任务流程'
  const index = selectedSub.value.sqlIndex != null ? `#${selectedSub.value.sqlIndex}` : ''
  return `子任务 ${index} 流程`.trim()
})

function shortTaskId(taskId) {
  if (!taskId) return '-'
  return taskId.length > 8 ? `${taskId.slice(0, 8)}…` : taskId
}

function statusType(status) {
  return {
    COMPLETED: 'success',
    COMPLETED_WITH_ERRORS: 'warning',
    RUNNING: 'warning',
    FAILED: 'danger',
    PENDING: 'info'
  }[status] || 'info'
}

function taskStatusLabel(status) {
  return {
    COMPLETED: '已完成',
    COMPLETED_WITH_ERRORS: '有失败',
    RUNNING: '运行中',
    FAILED: '失败',
    PENDING: '待处理'
  }[status] || status
}

function progressPercent(row) {
  const totalCount = row.totalCount || 0
  if (!totalCount) return 0
  const done = (row.successCount || 0) + (row.failedCount || 0) + (row.skippedCount || 0)
  return Math.min(100, Math.round((done / totalCount) * 100))
}

function progressStatus(row) {
  if (row.taskStatus === 'FAILED') return 'exception'
  if (row.taskStatus === 'COMPLETED') return 'success'
  if (row.taskStatus === 'COMPLETED_WITH_ERRORS') return 'warning'
  return undefined
}

async function copyTaskId(taskId) {
  if (!taskId) return
  try {
    await navigator.clipboard.writeText(taskId)
    ElMessage.success('已复制任务 ID')
  } catch {
    ElMessage.error('复制失败')
  }
}

async function fetchData() {
  loading.value = true
  const prevBatchId = selectedBatchTaskId.value
  const prevSubId = selectedSubTaskId.value
  try {
    const params = { page: currentPage.value, size: pageSize.value }
    const data = await getRecentTasks(params)
    const records = data?.records || data?.content || []
    tasks.value = records
    total.value = data?.total || data?.totalElements || records.length

    if (prevBatchId) {
      const batch = tasks.value.find(t => t.taskId === prevBatchId)
      if (batch) {
        await selectBatch(batch, false)
        if (prevSubId) {
          const sub = subTasks.value.find(s => s.subTaskId === prevSubId)
          if (sub) {
            selectSubTask(sub, false)
          }
        }
      } else {
        clearSelection()
      }
    } else if (route.query.taskId) {
      const batch = tasks.value.find(t => t.taskId === String(route.query.taskId))
      if (batch) await selectBatch(batch, true)
    }
  } catch {
    tasks.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadSubTasks(taskId) {
  if (!taskId) {
    subTasks.value = []
    return
  }
  subTasksLoading.value = true
  try {
    subTasks.value = await listSubTasks(taskId) || []
  } catch {
    subTasks.value = []
  } finally {
    subTasksLoading.value = false
  }
}

function clearSelection() {
  selectedBatchTaskId.value = ''
  selectedBatch.value = null
  selectedSubTaskId.value = ''
  selectedSub.value = null
  subTasks.value = []
  mobileDrawerVisible.value = false
}

async function selectBatch(row, autoPickSub = false) {
  if (!row?.taskId) return
  selectedBatchTaskId.value = row.taskId
  selectedBatch.value = row
  batchTableRef.value?.setCurrentRow?.(row)
  await loadSubTasks(row.taskId)
  if (autoPickSub && subTasks.value.length) {
    const running = subTasks.value.find(s => s.status === 'RUNNING')
    selectSubTask(running || subTasks.value[0], isNarrow.value)
  }
}

function selectSubTask(sub, openDrawer = true) {
  if (!sub?.subTaskId) return
  selectedSubTaskId.value = sub.subTaskId
  selectedSub.value = { ...sub }
  if (isNarrow.value && openDrawer) {
    mobileDrawerVisible.value = true
  }
}

function onBatchRowClick(row) {
  if (row.taskId === selectedBatchTaskId.value) return
  selectedSubTaskId.value = ''
  selectedSub.value = null
  mobileDrawerVisible.value = false
  selectBatch(row, false)
}

function onSubTaskSelect(sub) {
  selectSubTask(sub, true)
}

function updateViewportMode() {
  isNarrow.value = window.innerWidth < NARROW_BREAKPOINT
  if (!isNarrow.value) {
    mobileDrawerVisible.value = false
  }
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
  updateViewportMode()
  window.addEventListener('resize', updateViewportMode)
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
    if (selectedBatchTaskId.value === row.taskId) {
      loadSubTasks(row.taskId).then(() => {
        if (selectedSubTaskId.value) {
          const sub = subTasks.value.find(s => s.subTaskId === selectedSubTaskId.value)
          if (sub) selectedSub.value = { ...sub }
        }
      })
    }
  }
}, { deep: true })

watch(flowNodeUpdateSeq, () => {
  const update = notificationStore.lastFlowNodeUpdate
  if (!update?.taskId) return
  const batchId = update.taskId.includes('#') ? update.taskId.split('#')[0] : update.taskId
  if (batchId === selectedBatchTaskId.value) {
    loadSubTasks(batchId).then(() => {
      if (selectedSubTaskId.value) {
        const sub = subTasks.value.find(s => s.subTaskId === selectedSubTaskId.value)
        if (sub) selectedSub.value = { ...sub }
      }
    })
  }
})

onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer)
  window.removeEventListener('resize', updateViewportMode)
})
</script>

<style scoped>
.header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.flow-tracking-root {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.flow-tracking-main-split {
  flex: 1;
  min-height: 0;
}

.flow-tracking-split {
  flex: 1;
  min-height: 0;
  display: flex;
}

.flow-tracking-left {
  height: 100%;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-height: 0;
}

.flow-tracking-split.is-narrow .flow-tracking-left {
  flex: 1;
}

.flow-tracking-right {
  height: 100%;
  min-width: 0;
  min-height: 0;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 10px;
  background: var(--el-fill-color-blank);
}

.left-split-pane {
  flex: 1;
  min-height: 0;
  height: 100%;
}

.batch-table-wrap {
  height: 100%;
}

.sub-task-section {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding-top: 2px;
}

.sub-task-section__header {
  flex-shrink: 0;
}

.sub-task-section__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.task-id-cell {
  display: flex;
  align-items: center;
  gap: 4px;
}

.task-id-short {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
}

.progress-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.progress-cell :deep(.el-progress) {
  flex: 1;
  min-width: 60px;
}

.progress-text {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}
</style>

<style>
.flow-detail-drawer .el-drawer__body {
  padding: 12px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.flow-detail-drawer .flow-detail-panel {
  height: 100%;
}
</style>
