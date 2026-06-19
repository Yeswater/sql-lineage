<template>
  <!--
    @deprecated 流程跟踪页面已合并到 OpsCenter.vue（运维中心）
    请使用 /ops 路由替代 /flow-tracking
    该文件仅为向后兼容保留，后续版本将移除
  -->
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <div style="display: flex; align-items: center; gap: 12px">
            <strong>SQL 解析流程状态</strong>
            <el-tag v-if="autoRefreshEnabled" type="success" size="small" effect="dark">
              实时刷新中 {{ refreshInterval }}s
            </el-tag>
            <el-tag v-else type="info" size="small">暂停</el-tag>
          </div>
          <div style="display: flex; gap: 8px">
            <el-switch
              v-model="autoRefreshEnabled"
              active-text="自动刷新"
              inactive-text="手动"
              style="margin-right: 8px"
            />
            <el-input
              v-model="searchTaskId"
              placeholder="输入任务 ID 查询"
              style="width: 280px"
              clearable
              @keyup.enter="searchByTaskId"
            >
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
            </el-input>
            <el-button type="primary" @click="searchByTaskId">查询</el-button>
            <el-button @click="fetchTasks" :loading="loadingTasks">
              <el-icon><Refresh /></el-icon> 刷新
            </el-button>
          </div>
        </div>
      </template>

      <!-- 任务列表 -->
      <el-table :data="tasks" v-loading="loadingTasks" stripe style="width: 100%">
        <el-table-column prop="taskId" label="任务 ID" width="200" show-overflow-tooltip />
        <el-table-column prop="taskName" label="任务名称" width="140" show-overflow-tooltip />
        <el-table-column label="进度" width="280">
          <template #default="{ row }">
            <div style="display: flex; align-items: center; gap: 8px">
              <el-progress
                :percentage="progressPercent(row)"
                :status="row.taskStatus === 'FAILED' ? 'exception' : row.taskStatus === 'COMPLETED' ? 'success' : ''"
                :stroke-width="18"
                style="flex: 1"
              >
                <span style="font-size: 11px">
                  {{ row.successCount }}/{{ row.totalCount }}
                </span>
              </el-progress>
              <el-tooltip content="跳过" placement="top">
                <el-tag type="warning" size="small" v-if="row.skippedCount > 0">
                  {{ row.skippedCount }}
                </el-tag>
              </el-tooltip>
              <el-tooltip content="失败" placement="top">
                <el-tag type="danger" size="small" v-if="row.failedCount > 0">
                  {{ row.failedCount }}
                </el-tag>
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="taskStatus" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="taskStatusTag(row.taskStatus)" size="small" effect="dark">
              <template #default>
                <span style="display: flex; align-items: center; gap: 4px">
                  <span v-if="row.taskStatus === 'RUNNING'" class="running-dot"></span>
                  {{ taskStatusLabel(row.taskStatus) }}
                </span>
              </template>
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="errorMessage" label="错误信息" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="创建时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="showFlowNodes(row.taskId)">
              <el-icon><Connection /></el-icon> 流程详情
            </el-button>
            <el-button size="small" type="warning" link @click="handleRetryTask(row.taskId)"
                       v-if="row.failedCount > 0">
              <el-icon><Refresh /></el-icon> 重试
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty v-if="!tasks.length && !loadingTasks" description="暂无任务数据" style="padding: 40px" />

      <!-- 分页 -->
      <div style="display: flex; justify-content: flex-end; margin-top: 16px" v-if="!isSearchMode && total > 0">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 流程详情对话框 -->
    <el-dialog v-model="flowDialogVisible" title="流程执行详情" width="820px" top="3vh">
      <div v-loading="loadingFlowNodes">
        <!-- 任务概览 -->
        <el-card shadow="never" style="margin-bottom: 16px" v-if="currentTask">
          <el-descriptions :column="4" border size="small">
            <el-descriptions-item label="任务名称">{{ currentTask.taskName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="taskStatusTag(currentTask.taskStatus)" size="small">
                {{ taskStatusLabel(currentTask.taskStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="进度">
              {{ currentTask.successCount }}/{{ currentTask.totalCount }}
              (失败 {{ currentTask.failedCount }}, 跳过 {{ currentTask.skippedCount }})
            </el-descriptions-item>
            <el-descriptions-item label="耗时">
              {{ taskDuration(currentTask) }}
            </el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- Flow 节点时间线 -->
        <el-timeline v-if="sortedFlowNodes.length">
          <el-timeline-item
            v-for="node in sortedFlowNodes"
            :key="node.id"
            :timestamp="formatTime(node.completedAt || node.startedAt)"
            :type="nodeStatusTimelineType(node)"
            :hollow="node.nodeStatus === 'PENDING'"
            placement="top"
          >
            <el-card shadow="never" :body-style="{ padding: '12px' }">
              <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 6px">
                <strong>{{ nodeNameLabel(node.nodeName) }}</strong>
                <el-tag :type="nodeStatusTag(node.nodeStatus)" size="small" effect="dark">
                  <span v-if="node.nodeStatus === 'RUNNING'" class="running-dot" style="display: inline-block; margin-right: 4px"></span>
                  {{ nodeStatusLabel(node.nodeStatus) }}
                </el-tag>
                <span v-if="node.durationMs" style="font-size: 11px; color: #909399">
                  <el-icon style="vertical-align: middle"><Timer /></el-icon>
                  {{ formatDuration(node.durationMs) }}
                </span>
              </div>

              <!-- 输入数据 -->
              <div v-if="node.inputData" style="margin-bottom: 4px; font-size: 12px; color: #606266">
                <span style="color: #909399">输入：</span>{{ node.inputData }}
              </div>

              <!-- 输出数据 -->
              <div v-if="node.outputData" style="margin-bottom: 4px; font-size: 12px; color: #606266">
                <span style="color: #909399">输出：</span>{{ node.outputData }}
              </div>

              <!-- 错误信息 -->
              <div v-if="node.errorMessage" style="margin-top: 4px">
                <el-alert
                  :title="node.errorMessage"
                  type="error"
                  :closable="false"
                  show-icon
                  style="font-size: 12px"
                />
              </div>
            </el-card>
          </el-timeline-item>
        </el-timeline>

        <!-- 空状态 -->
        <div v-else style="text-align: center; padding: 40px">
          <el-empty v-if="!loadingFlowNodes" description="暂无流程节点数据" />
        </div>

        <!-- 错误日志列表 -->
        <el-card shadow="never" style="margin-top: 16px" v-if="currentTaskErrors.length">
          <template #header>
            <div style="display: flex; align-items: center; justify-content: space-between">
              <strong>错误日志 ({{ currentTaskErrors.length }})</strong>
              <el-button size="small" type="warning" @click="handleRetryAll(currentTask.taskId)">
                <el-icon><Refresh /></el-icon> 全部重试
              </el-button>
            </div>
          </template>
          <el-table :data="currentTaskErrors" size="small" stripe>
            <el-table-column prop="errorType" label="类型" width="120">
              <template #default="{ row }">
                <el-tag :type="errorTypeTag(row.errorType)" size="small">
                  {{ row.errorType }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="errorMessage" label="错误信息" min-width="200" show-overflow-tooltip />
            <el-table-column prop="retryStatus" label="重试状态" width="100">
              <template #default="{ row }">
                <el-tag :type="retryStatusTag(row.retryStatus)" size="small">
                  {{ retryStatusLabel(row.retryStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ row }">
                <el-button size="small" type="primary" link
                           @click="handleRetry(row.id)"
                           :disabled="row.retryStatus === 'RESOLVED'">
                  重试
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { getRecentTasks, getTaskDetail, getFlowNodes, retryErrorLog, retryTaskErrors } from '../api/system'
import { Search, Refresh, Connection, Timer } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const loadingTasks = ref(false)
const tasks = ref([])
const searchTaskId = ref('')

// 分页
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)
const isSearchMode = ref(false)

// 自动刷新
const autoRefreshEnabled = ref(false)
const refreshInterval = 3
let refreshTimer = null

// 流程详情
const flowDialogVisible = ref(false)
const loadingFlowNodes = ref(false)
const flowNodes = ref([])
const currentTask = ref(null)
const currentTaskErrors = ref([])

// 排序后的流程节点
const sortedFlowNodes = computed(() => {
  return [...flowNodes.value].sort((a, b) => (a.nodeOrder || 0) - (b.nodeOrder || 0))
})

function formatTime(t) {
  if (!t) return '-'
  return new Date(t).toLocaleString('zh-CN')
}

function formatDuration(ms) {
  if (!ms) return '-'
  if (ms < 1000) return ms + 'ms'
  if (ms < 60000) return (ms / 1000).toFixed(1) + 's'
  return Math.floor(ms / 60000) + 'm ' + Math.floor((ms % 60000) / 1000) + 's'
}

function taskDuration(task) {
  if (!task?.startedAt) return '-'
  const start = new Date(task.startedAt)
  const end = task.completedAt ? new Date(task.completedAt) : new Date()
  return formatDuration(end - start)
}

function progressPercent(row) {
  if (row.totalCount === 0) return 0
  return Math.round(((row.successCount + row.failedCount + row.skippedCount) / row.totalCount) * 100)
}

// ---- 状态映射 ----

function taskStatusTag(status) {
  const map = { PENDING: 'info', RUNNING: 'primary', COMPLETED: 'success', FAILED: 'danger' }
  return map[status] || ''
}

function taskStatusLabel(status) {
  const map = { PENDING: '待处理', RUNNING: '运行中', COMPLETED: '已完成', FAILED: '失败' }
  return map[status] || status
}

function nodeNameLabel(name) {
  const map = {
    BATCH_START: '批处理启动',
    excel_parse: 'Excel 解析',
    normalize_sql: 'SQL 规范化',
    check_duplicate: 'MD5 去重检查',
    extract_tables: '提取表名',
    build_context: '构建上下文',
    ai_analyze: 'AI 血缘分析',
    parse_response: '解析 AI 响应',
    persist_result: '持久化结果'
  }
  return map[name] || name
}

function nodeStatusTag(status) {
  const map = { PENDING: 'info', RUNNING: 'primary', COMPLETED: 'success', FAILED: 'danger', SKIPPED: 'warning' }
  return map[status] || ''
}

function nodeStatusLabel(status) {
  const map = { PENDING: '待执行', RUNNING: '执行中', COMPLETED: '已完成', FAILED: '失败', SKIPPED: '已跳过' }
  return map[status] || status
}

function nodeStatusTimelineType(node) {
  const map = { COMPLETED: 'primary', FAILED: 'danger', SKIPPED: 'warning', RUNNING: 'warning' }
  return map[node.nodeStatus] || 'info'
}

function errorTypeTag(type) {
  const map = { AI_TIMEOUT: 'danger', AI_PARSE_ERROR: 'warning', SQL_EMPTY: 'info', DB_ERROR: 'danger', GRAPH_ERROR: 'danger', UNKNOWN: 'info' }
  return map[type] || 'info'
}

function retryStatusTag(status) {
  const map = { PENDING: 'info', RETRYING: 'warning', RESOLVED: 'success', ABANDONED: 'danger' }
  return map[status] || ''
}

function retryStatusLabel(status) {
  const map = { PENDING: '待重试', RETRYING: '重试中', RESOLVED: '已解决', ABANDONED: '已放弃' }
  return map[status] || status
}

// ---- 数据获取 ----

async function fetchTasks() {
  loadingTasks.value = true
  try {
    const res = await getRecentTasks({ page: currentPage.value, size: pageSize.value })
    const pageData = res.data || res
    tasks.value = pageData.records || []
    total.value = pageData.total || 0
    currentPage.value = pageData.current || 1
  } catch (e) {
    console.error('获取任务列表失败:', e)
    tasks.value = []
    total.value = 0
  } finally {
    loadingTasks.value = false
  }
}

function handlePageChange(page) {
  currentPage.value = page
  isSearchMode.value = false
  searchTaskId.value = ''
  fetchTasks()
}

function handleSizeChange(size) {
  pageSize.value = size
  currentPage.value = 1
  isSearchMode.value = false
  searchTaskId.value = ''
  fetchTasks()
}

async function searchByTaskId() {
  if (!searchTaskId.value.trim()) {
    isSearchMode.value = false
    currentPage.value = 1
    fetchTasks()
    return
  }

  loadingTasks.value = true
  isSearchMode.value = true
  try {
    const res = await getTaskDetail(searchTaskId.value.trim())
    if (res.data && res.data.task) {
      tasks.value = [res.data.task]
      total.value = 1
    } else {
      tasks.value = []
      total.value = 0
      ElMessage.warning('未找到该任务')
    }
  } catch (e) {
    tasks.value = []
    total.value = 0
    ElMessage.error('查询失败: ' + (e.message || '请求错误'))
  } finally {
    loadingTasks.value = false
  }
}

async function showFlowNodes(taskId) {
  flowDialogVisible.value = true
  loadingFlowNodes.value = true
  flowNodes.value = []
  currentTask.value = null
  currentTaskErrors.value = []

  try {
    // 同时获取任务详情和流程节点
    const [taskRes, nodesRes] = await Promise.all([
      getTaskDetail(taskId),
      getFlowNodes({ taskId })
    ])

    if (taskRes.data) {
      currentTask.value = taskRes.data.task || null
      currentTaskErrors.value = taskRes.data.errors || []
      // 如果 taskRes 中有 flowNodes 优先使用
      if (taskRes.data.flowNodes?.length) {
        flowNodes.value = taskRes.data.flowNodes
      } else {
        flowNodes.value = nodesRes.data || []
      }
    } else {
      flowNodes.value = nodesRes.data || []
    }
  } catch (e) {
    ElMessage.error('获取流程节点失败')
  } finally {
    loadingFlowNodes.value = false
  }
}

async function handleRetry(errorLogId) {
  try {
    const res = await retryErrorLog(errorLogId)
    ElMessage.success(res.data || '已提交重试')
  } catch (e) {
    ElMessage.error('重试失败')
  }
}

async function handleRetryAll(taskId) {
  try {
    const res = await retryTaskErrors(taskId)
    ElMessage.success(res.data || '已提交全部重试')
  } catch (e) {
    ElMessage.error('批量重试失败')
  }
}

async function handleRetryTask(taskId) {
  try {
    const res = await retryTaskErrors(taskId)
    ElMessage.success(res.data || '已提交任务重试')
  } catch (e) {
    ElMessage.error('任务重试失败')
  }
}

// ---- 自动刷新逻辑 ----

function startAutoRefresh() {
  stopAutoRefresh()
  refreshTimer = setInterval(() => {
    if (autoRefreshEnabled.value) {
      fetchTasks()

      // 如果流程详情对话框打开且有 RUNNING 任务，刷新流程节点和任务详情
      if (flowDialogVisible.value && currentTask.value?.taskId) {
        const taskId = currentTask.value.taskId
        Promise.all([
          getTaskDetail(taskId),
          getFlowNodes({ taskId })
        ])
          .then(([taskRes, nodesRes]) => {
            if (taskRes.data?.task) {
              currentTask.value = taskRes.data.task
              currentTaskErrors.value = taskRes.data.errors || []
            }
            if (nodesRes.data) flowNodes.value = nodesRes.data
          })
          .catch(() => {})
      }
    }
  }, refreshInterval * 1000)
}

function stopAutoRefresh() {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
}

onMounted(() => {
  fetchTasks()
  startAutoRefresh()
})

onBeforeUnmount(() => {
  stopAutoRefresh()
})
</script>

<style scoped>
/* 运行中状态脉冲动画 */
.running-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #409eff;
  animation: pulse 1.5s ease-in-out infinite;
}

@keyframes pulse {
  0%, 100% {
    opacity: 1;
    transform: scale(1);
  }
  50% {
    opacity: 0.5;
    transform: scale(1.3);
  }
}
</style>
