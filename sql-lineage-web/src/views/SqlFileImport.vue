<template>
  <div class="page-container sql-file-import">
    <div class="page-header">
      <h2>批量导入</h2>
      <p class="page-desc">支持多文件上传，实时跟踪每条 SQL 的分析进度</p>
    </div>

    <el-row :gutter="24">
      <el-col :span="14">
        <el-card shadow="never">
          <template #header><span>文件上传</span></template>

          <el-upload
            ref="uploadRef"
            drag
            multiple
            :auto-upload="false"
            :limit="10"
            accept=".sql"
            :on-change="handleFileChange"
            :on-remove="handleFileRemove"
            :on-exceed="handleExceed"
            :file-list="fileList"
          >
            <el-icon class="upload-icon" :size="48"><UploadFilled /></el-icon>
            <div class="upload-text">
              将 <strong>.sql</strong> 文件拖拽到此处，或<em>点击选择</em>（最多 10 个）
            </div>
          </el-upload>

          <div class="options">
            <el-form label-width="120px">
              <el-form-item label="AI 增强解析">
                <el-switch v-model="enableAi" active-text="启用" inactive-text="禁用" />
              </el-form-item>
            </el-form>
          </div>

          <div class="action-bar">
            <el-button type="primary" size="large" :loading="importing" :disabled="!fileList.length" @click="doImport">
              {{ importing ? '导入中...' : '开始导入' }}
            </el-button>
            <el-button size="large" @click="resetForm">重置</el-button>
          </div>
        </el-card>
      </el-col>

      <el-col :span="10">
        <el-card shadow="never">
          <template #header><span>导入队列</span></template>

          <el-empty v-if="!queue.length" description="选择文件后点击「开始导入」" />

          <div v-for="item in queue" :key="item.uid" class="queue-item">
            <div class="queue-head">
              <span class="file-name">{{ item.fileName }}</span>
              <el-tag size="small" :type="statusTagType(item.status)">{{ statusLabel(item.status) }}</el-tag>
            </div>
            <el-progress
              :percentage="item.percent"
              :status="item.status === 'failed' ? 'exception' : item.status === 'done' ? 'success' : undefined"
              :stroke-width="10"
            />
            <p v-if="item.taskId" class="task-id">任务 ID：{{ item.taskId }}</p>
            <p v-if="item.error" class="error-text">{{ item.error }}</p>
            <el-button
              v-if="item.status === 'failed'"
              size="small"
              type="primary"
              link
              @click="retryFile(item)"
            >重试</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import { importSqlFile } from '../api/lineage'
import { getTaskDetail } from '../api/system'
import { useNotificationStore } from '../stores/notificationStore'

const notificationStore = useNotificationStore()
const uploadRef = ref(null)
const fileList = ref([])
const enableAi = ref(true)
const importing = ref(false)
const queue = ref([])
let pollTimer = null

function handleFileChange(file, files) {
  fileList.value = files
}

function handleFileRemove(file, files) {
  fileList.value = files
}

function handleExceed() {
  ElMessage.warning('最多同时上传 10 个文件')
}

function statusLabel(status) {
  const map = { pending: '等待', running: '进行中', done: '完成', failed: '失败' }
  return map[status] || status
}

function statusTagType(status) {
  const map = { pending: 'info', running: 'warning', done: 'success', failed: 'danger' }
  return map[status] || 'info'
}

function calcPercent(task) {
  if (!task) return 0
  const total = task.totalCount || 0
  const done = (task.successCount || 0) + (task.failedCount || 0) + (task.skippedCount || 0)
  return total > 0 ? Math.min(100, Math.round((done * 100) / total)) : 0
}

function isTerminal(status) {
  return ['COMPLETED', 'COMPLETED_WITH_ERRORS', 'FAILED'].includes(status)
}

async function pollQueueProgress() {
  for (const item of queue.value) {
    if (!item.taskId || item.status === 'done' || item.status === 'failed') continue

    const wsProgress = notificationStore.getImportProgress(item.taskId)
    if (wsProgress) {
      item.percent = wsProgress.percent
      if (isTerminal(wsProgress.taskStatus)) {
        item.status = wsProgress.taskStatus === 'FAILED' ? 'failed' : 'done'
        item.percent = 100
      } else {
        item.status = 'running'
      }
      continue
    }

    try {
      const detail = await getTaskDetail(item.taskId)
      const task = detail?.task
      if (task) {
        item.percent = calcPercent(task)
        if (isTerminal(task.taskStatus)) {
          item.status = task.taskStatus === 'FAILED' ? 'failed' : 'done'
          item.percent = 100
        } else {
          item.status = 'running'
        }
      }
    } catch {
      // 轮询失败时保持当前状态
    }
  }
}

async function importOne(fileItem) {
  const row = {
    uid: fileItem.uid,
    fileName: fileItem.name,
    status: 'running',
    percent: 0,
    taskId: '',
    error: '',
    raw: fileItem.raw
  }
  queue.value.push(row)

  try {
    const res = await importSqlFile(fileItem.raw, enableAi.value)
    row.taskId = res.taskId
    row.percent = 5
    await pollQueueProgress()
  } catch (e) {
    row.status = 'failed'
    row.percent = 100
    row.error = e?.message || '上传失败'
  }
}

async function doImport() {
  if (!fileList.value.length) return
  importing.value = true
  queue.value = []

  for (const file of fileList.value) {
    await importOne(file)
  }

  pollTimer = setInterval(pollQueueProgress, 2000)
  await pollQueueProgress()
  importing.value = false
}

async function retryFile(item) {
  item.status = 'running'
  item.percent = 0
  item.error = ''
  item.taskId = ''
  try {
    const res = await importSqlFile(item.raw, enableAi.value)
    item.taskId = res.taskId
  } catch (e) {
    item.status = 'failed'
    item.error = e?.message || '重试失败'
  }
}

function resetForm() {
  fileList.value = []
  queue.value = []
  importing.value = false
  uploadRef.value?.clearFiles()
}

onMounted(() => {
  notificationStore.connectWebSocket()
})

onBeforeUnmount(() => {
  if (pollTimer) clearInterval(pollTimer)
  notificationStore.disconnectWebSocket()
})
</script>

<style scoped>
.sql-file-import { padding: 24px; }
.page-header { margin-bottom: 20px; }
.page-header h2 { margin: 0 0 6px; font-size: 22px; }
.page-desc { margin: 0; color: #909399; font-size: 14px; }
.upload-icon { margin-bottom: 8px; color: #c0c4cc; }
.options { margin-top: 20px; padding-top: 16px; border-top: 1px solid #ebeef5; }
.action-bar { margin-top: 20px; display: flex; gap: 12px; }
.queue-item { margin-bottom: 16px; padding-bottom: 12px; border-bottom: 1px solid #ebeef5; }
.queue-head { display: flex; justify-content: space-between; margin-bottom: 8px; }
.file-name { font-size: 13px; font-weight: 500; }
.task-id { font-size: 12px; color: #909399; margin: 4px 0 0; }
.error-text { font-size: 12px; color: #f56c6c; margin: 4px 0 0; }
</style>
