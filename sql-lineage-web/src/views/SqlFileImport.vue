<template>
  <div class="page-container sql-file-import">
    <!-- 页面标题 -->
    <div class="page-header">
      <h2>批量导入</h2>
      <p class="page-desc">上传 SQL 文件，自动解析并生成血缘分析结果</p>
    </div>

    <el-row :gutter="24">
      <!-- 左栏：上传区域 -->
      <el-col :span="14">
        <el-card shadow="never">
          <template #header>
            <span>文件上传</span>
          </template>

          <!-- 拖拽上传 -->
          <el-upload
            ref="uploadRef"
            drag
            :auto-upload="false"
            :limit="1"
            accept=".sql"
            :on-change="handleFileChange"
            :on-exceed="handleExceed"
          >
            <el-icon class="upload-icon" :size="48"><UploadFilled /></el-icon>
            <div class="upload-text">
              将 <strong>.sql</strong> 文件拖拽到此处，或<em>点击选择</em>
            </div>
            <template #tip>
              <div class="upload-tip">
                支持单个 .sql 文件上传，文件内可包含多条 SQL 语句
              </div>
            </template>
          </el-upload>

          <!-- 已选文件信息 -->
          <div v-if="selectedFile" class="file-info">
            <el-tag closable @close="clearFile" type="info">
              {{ selectedFile.name }}（{{ formatSize(selectedFile.size) }}）
            </el-tag>
          </div>

          <!-- 配置选项 -->
          <div class="options">
            <el-form label-width="120px">
              <el-form-item label="AI 增强解析">
                <el-switch
                  v-model="enableAi"
                  active-text="启用"
                  inactive-text="禁用"
                />
                <div class="option-desc">启用后，AI 将辅助识别复杂 SQL 中的血缘关系</div>
              </el-form-item>
            </el-form>
          </div>

          <!-- 导入按钮 -->
          <div class="action-bar">
            <el-button
              type="primary"
              size="large"
              :loading="importing"
              :disabled="!selectedFile"
              @click="doImport"
            >
              {{ importing ? '导入中...' : '开始导入' }}
            </el-button>
            <el-button size="large" @click="resetForm">重置</el-button>
          </div>
        </el-card>
      </el-col>

      <!-- 右栏：进度和结果 -->
      <el-col :span="10">
        <el-card shadow="never">
          <template #header>
            <span>导入结果</span>
          </template>

          <!-- 进度条 -->
          <div v-if="importing" class="progress-section">
            <el-progress
              :percentage="progressPercent"
              :status="progressStatus"
              :stroke-width="12"
              striped
              striped-flow
              :duration="6"
            />
            <p class="progress-text">{{ progressText }}</p>
          </div>

          <!-- 空状态 -->
          <div v-if="!importing && !importResult" class="empty-state">
            <el-empty description="选择文件后点击「开始导入」" />
          </div>

          <!-- 导入成功 -->
          <div v-if="importResult && !importing" class="result-section">
            <el-result
              icon="success"
              title="导入成功"
              :sub-title="`任务 ID：${importResult.taskId || importResult.id}`"
            >
              <template #extra>
                <el-button type="primary" @click="goToList">查看分析列表</el-button>
                <el-button @click="resetForm">继续导入</el-button>
              </template>
            </el-result>
            <el-descriptions
              v-if="importResult"
              :column="1"
              border
              class="result-detail"
              size="small"
            >
              <el-descriptions-item label="任务 ID">{{ importResult.taskId }}</el-descriptions-item>
              <el-descriptions-item label="解析 SQL 条数">{{ importResult.totalStatements ?? '-' }}</el-descriptions-item>
              <el-descriptions-item label="文件名">{{ importResult.fileName ?? '-' }}</el-descriptions-item>
            </el-descriptions>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import { importSqlFile } from '../api/lineage.js'

const router = useRouter()

/** 上传组件引用 */
const uploadRef = ref(null)

/** 已选择的文件 */
const selectedFile = ref(null)

/** AI 增强开关 */
const enableAi = ref(true)

/** 导入进行中 */
const importing = ref(false)

/** 导入进度百分比 */
const progressPercent = ref(0)

/** 进度条状态 */
const progressStatus = ref('')

/** 进度文本 */
const progressText = ref('')

/** 导入结果 */
const importResult = ref(null)

/**
 * 文件选择变化处理
 */
function handleFileChange(file) {
  selectedFile.value = file.raw || file
  importResult.value = null
  progressPercent.value = 0
  progressStatus.value = ''
}

/**
 * 超出文件数量限制
 */
function handleExceed() {
  ElMessage.warning('仅支持上传一个文件')
}

/**
 * 清除已选文件
 */
function clearFile() {
  selectedFile.value = null
  if (uploadRef.value) {
    uploadRef.value.clearFiles()
  }
}

/**
 * 格式化文件大小
 */
function formatSize(bytes) {
  if (!bytes) return ''
  const units = ['B', 'KB', 'MB', 'GB']
  let i = 0
  let size = bytes
  while (size >= 1024 && i < units.length - 1) {
    size /= 1024
    i++
  }
  return `${size.toFixed(1)} ${units[i]}`
}

/**
 * 执行导入
 */
async function doImport() {
  if (!selectedFile.value) return

  importing.value = true
  importResult.value = null
  progressPercent.value = 10
  progressText.value = '正在上传文件...'

  // 模拟进度动画（前端无法获取真实进度，展示友好动效）
  const progressTimer = setInterval(() => {
    progressPercent.value += Math.random() * 8
    if (progressPercent.value >= 90) {
      progressPercent.value = 90
      clearInterval(progressTimer)
    }
  }, 500)

  try {
    const res = await importSqlFile(selectedFile.value, enableAi.value)
    clearInterval(progressTimer)

    progressPercent.value = 100
    progressStatus.value = 'success'
    progressText.value = '导入完成'
    importResult.value = res.data
  } catch (e) {
    clearInterval(progressTimer)
    progressPercent.value = 100
    progressStatus.value = 'exception'
    progressText.value = '导入失败，请重试'
  } finally {
    importing.value = false
  }
}

/**
 * 跳转到分析列表
 */
function goToList() {
  router.push('/analyses')
}

/**
 * 重置表单
 */
function resetForm() {
  selectedFile.value = null
  enableAi.value = true
  importing.value = false
  progressPercent.value = 0
  progressStatus.value = ''
  progressText.value = ''
  importResult.value = null
  if (uploadRef.value) {
    uploadRef.value.clearFiles()
  }
}
</script>

<style scoped>
.sql-file-import {
  padding: 24px;
}

.page-header {
  margin-bottom: 20px;
}

.page-header h2 {
  margin: 0 0 6px 0;
  font-size: 22px;
  color: #303133;
}

.page-desc {
  margin: 0;
  font-size: 14px;
  color: #909399;
}

.upload-icon {
  margin-bottom: 8px;
  color: #c0c4cc;
}

.upload-text {
  font-size: 14px;
  color: #606266;
}

.upload-text em {
  color: #409eff;
  font-style: normal;
  text-decoration: underline;
}

.upload-tip {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.file-info {
  margin-top: 16px;
}

.options {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #ebeef5;
}

.option-desc {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}

.action-bar {
  margin-top: 20px;
  display: flex;
  gap: 12px;
}

.progress-section {
  padding: 40px 0;
  text-align: center;
}

.progress-text {
  margin-top: 12px;
  font-size: 14px;
  color: #909399;
}

.empty-state {
  padding: 60px 0;
  display: flex;
  justify-content: center;
}

.result-section {
  text-align: center;
}

.result-detail {
  margin-top: 16px;
  text-align: left;
}
</style>
