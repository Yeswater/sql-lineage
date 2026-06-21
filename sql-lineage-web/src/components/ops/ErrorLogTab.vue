<template>
  <div class="ops-tab-page">
    <div class="ops-tab-header">
      <span><strong>错误日志管理</strong></span>
      <div class="ops-tab-actions">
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

    <TableScrollWrap ref="tableWrapRef" v-slot="{ tableHeight }">
      <el-table :data="errorLogs" v-loading="loading" stripe size="small" style="width: 100%" :height="tableHeight">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="taskId" label="任务 ID" width="150" :show-overflow-tooltip="cellOverflowTooltip" />
        <el-table-column prop="errorType" label="错误类型" width="100">
          <template #default="{ row }">
            <el-tag :type="errorTypeTag(row.errorType)" size="small">{{ row.errorType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="errorMessage" label="错误信息" min-width="200" :show-overflow-tooltip="cellOverflowTooltip" />
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="发生时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING'"
              text
              size="small"
              :loading="retryingId === row.id"
              @click="retry(row.id)"
            >
              重试
            </el-button>
            <el-button text size="small" @click="diagnose(row)">AI 诊断</el-button>
            <el-button text size="small" @click="viewDetail(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <OpsDiagnoseDialog ref="diagnoseDialogRef" />

    <div v-if="total > 0" class="ops-tab-footer">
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
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { listErrorLogs, retryErrorLog } from '../../api/system'
import { formatTime } from '../../shared/utils'
import TableScrollWrap from '../layout/TableScrollWrap.vue'
import OpsDiagnoseDialog from './OpsDiagnoseDialog.vue'

const loading = ref(false)
const batchRetrying = ref(false)
const retryingId = ref(null)
const errorLogs = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)
const filterStatus = ref('')
const tableWrapRef = ref(null)
const diagnoseDialogRef = ref(null)

/** 表格溢出预览：限制尺寸，随视口自适应 */
const cellOverflowTooltip = {
  popperClass: 'table-cell-tooltip',
  placement: 'top-start'
}

function errorTypeTag(type) {
  const map = { PARSE: 'danger', TIMEOUT: 'warning', NETWORK: 'info', EXECUTION: 'warning' }
  return map[type] || 'info'
}

function statusTag(status) {
  const map = { PENDING: 'danger', RETRYING: 'warning', RESOLVED: 'success', ABANDONED: 'info' }
  return map[status] || 'info'
}

async function fetchData() {
  loading.value = true
  try {
    const data = await listErrorLogs(
      currentPage.value,
      pageSize.value,
      filterStatus.value || ''
    )
    const records = data?.records || data?.content || []
    errorLogs.value = records.map(row => ({
      ...row,
      status: row.status || row.retryStatus
    }))
    total.value = data?.total || data?.totalElements || errorLogs.value.length
  } catch {
    errorLogs.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function handleBatchRetry() {
  batchRetrying.value = true
  try {
    const { default: api } = await import('../../api/request')
    await api.put('/ops/error-logs/batch-retry')
    ElMessage.success('批量重试请求已提交')
    fetchData()
  } catch {
    ElMessage.error('批量重试失败')
  } finally {
    batchRetrying.value = false
  }
}

async function retry(id) {
  retryingId.value = id
  try {
    await retryErrorLog(id)
    ElMessage.success('重试请求已提交')
    fetchData()
  } catch {
    ElMessage.error('重试失败')
  } finally {
    retryingId.value = null
  }
}

function viewDetail(row) {
  ElMessage.info(`错误详情: ${row.errorMessage}`)
}

function diagnose(row) {
  diagnoseDialogRef.value?.open({ errorLogId: row.id, taskId: row.taskId })
}

onMounted(fetchData)
</script>

<style scoped>
.ops-tab-page {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.ops-tab-header {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.ops-tab-actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.ops-tab-page :deep(.table-scroll-wrap) {
  flex: 1;
  min-height: 0;
}

.ops-tab-footer {
  flex-shrink: 0;
  display: flex;
  justify-content: flex-end;
  padding-top: 12px;
}
</style>
