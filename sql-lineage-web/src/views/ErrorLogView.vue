<template>
  <!--
    @deprecated 错误日志页面已合并到 OpsCenter.vue（运维中心）
    请使用 /ops?tab=error-logs 路由替代 /errors
    该文件仅为向后兼容保留，后续版本将移除
  -->
  <div class="page-container">
    <!-- 页面标题 -->
    <el-card shadow="never" style="margin-bottom: 16px">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <span><strong>错误日志管理</strong></span>
          <div style="display: flex; gap: 8px">
            <el-select v-model="filterStatus" placeholder="过滤状态" clearable style="width: 140px" @change="fetchData">
              <el-option label="全部" value="" />
              <el-option label="待重试" value="PENDING" />
              <el-option label="重试中" value="RETRYING" />
              <el-option label="已解决" value="RESOLVED" />
              <el-option label="已废弃" value="ABANDONED" />
            </el-select>
            <el-button type="warning" :loading="batchRetrying" @click="handleBatchRetry">
              <el-icon><Refresh /></el-icon> 批量重试
            </el-button>
          </div>
        </div>
      </template>

      <el-table :data="errorLogs" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="taskId" label="任务 ID" width="200" show-overflow-tooltip />
        <el-table-column prop="errorType" label="错误类型" width="120">
          <template #default="{ row }">
            <el-tag :type="errorTypeTag(row.errorType)" size="small">{{ row.errorType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="errorMessage" label="错误信息" min-width="250" show-overflow-tooltip />
        <el-table-column prop="retryStatus" label="重试状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.retryStatus)" size="small">{{ statusLabel(row.retryStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="retryCount" label="重试次数" width="80" />
        <el-table-column label="SQL 预览" min-width="200">
          <template #default="{ row }">
            <div class="sql-preview">{{ row.sqlText?.substring(0, 80) }}...</div>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="时间" width="170">
          <template #default="{ row }">
            {{ formatTime(row.createdAt) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button
              size="small"
              type="primary"
              :disabled="row.retryStatus === 'RESOLVED' || row.retryStatus === 'RETRYING'"
              :loading="retryingId === row.id"
              @click="handleRetry(row)"
            >
              {{ row.retryStatus === 'RESOLVED' ? '已解决' : '重试' }}
            </el-button>
            <el-button
              size="small"
              type="info"
              link
              @click="router.push('/flow-tracking')"
              v-if="row.taskId"
            >
              流程
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div style="display: flex; justify-content: center; margin-top: 20px">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchData"
          @current-change="fetchData"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listErrorLogs, retryErrorLog } from '../api/system'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'

const router = useRouter()
const loading = ref(false)
const errorLogs = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)
const filterStatus = ref('')
const retryingId = ref(null)
const batchRetrying = ref(false)

function formatTime(t) {
  return t ? new Date(t).toLocaleString('zh-CN') : '-'
}

function errorTypeTag(type) {
  const map = { AI_TIMEOUT: 'danger', AI_PARSE_ERROR: 'warning', SQL_EMPTY: 'info', DB_ERROR: 'danger', GRAPH_ERROR: 'danger', UNKNOWN: '' }
  return map[type] || ''
}

function statusTag(status) {
  const map = { PENDING: 'warning', RETRYING: 'primary', RESOLVED: 'success', ABANDONED: 'info' }
  return map[status] || ''
}

function statusLabel(status) {
  const map = { PENDING: '待重试', RETRYING: '重试中', RESOLVED: '已解决', ABANDONED: '已废弃' }
  return map[status] || status
}

async function fetchData() {
  loading.value = true
  try {
    const res = await listErrorLogs(currentPage.value, pageSize.value, filterStatus.value)
    if (res && res.data) {
      errorLogs.value = res.data.records || []
      total.value = res.data.total || 0
    }
  } catch (e) {
    console.error('加载错误日志失败:', e)
    errorLogs.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function handleRetry(row) {
  retryingId.value = row.id
  try {
    const res = await retryErrorLog(row.id)
    ElMessage.success(res.data || '已提交重试')
    fetchData()
  } catch (e) {
    ElMessage.error('重试失败: ' + (e.message || '请求错误'))
  } finally {
    retryingId.value = null
  }
}

async function handleBatchRetry() {
  batchRetrying.value = true
  try {
    const pendingLogs = errorLogs.value.filter(r => r.retryStatus === 'PENDING')
    if (pendingLogs.length === 0) {
      ElMessage.info('没有待重试的错误记录')
      return
    }

    let successCount = 0
    for (const log of pendingLogs) {
      try {
        await retryErrorLog(log.id)
        successCount++
      } catch (e) {
        console.warn('重试失败 id=' + log.id, e)
      }
    }
    ElMessage.success(`已提交 ${successCount}/${pendingLogs.length} 个重试`)
    fetchData()
  } catch (e) {
    ElMessage.error('批量重试失败')
  } finally {
    batchRetrying.value = false
  }
}

onMounted(fetchData)
</script>

<style scoped>
.sql-preview {
  font-family: 'SF Mono', Monaco, monospace;
  font-size: 12px;
  color: #555;
  background: #f5f5f5;
  padding: 2px 6px;
  border-radius: 3px;
}
</style>
