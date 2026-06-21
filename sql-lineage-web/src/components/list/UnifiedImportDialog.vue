<template>
  <el-dialog v-model="dialogVisible" title="导入分析" width="720px" destroy-on-close @closed="resetAll">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="单条 SQL" name="sql">
        <el-input v-model="sqlText" type="textarea" :rows="10" placeholder="请输入 SQL 语句..." />
        <div class="preflight-row">
          <el-button size="small" :loading="preflightLoading" @click="runPreflight('单条SQL.sql', sqlText)">AI 预检</el-button>
          <el-switch v-model="strictMode" size="small" active-text="严格模式" inactive-text="宽松" />
        </div>
        <ImportPreflightCard v-if="preflightResult" :result="preflightResult" />
        <p class="hint">分析模式与 AI 开关请在「系统设置 → 解析引擎配置」中调整</p>
      </el-tab-pane>
      <el-tab-pane label="Excel" name="excel">
        <el-upload drag :auto-upload="false" :limit="1" :on-change="onExcelChange" accept=".xlsx,.xls">
          <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
          <div class="el-upload__text">拖拽 Excel 到此处，或 <em>点击上传</em></div>
        </el-upload>
      </el-tab-pane>
      <el-tab-pane label="JSON" name="json">
        <el-alert type="info" :closable="false" show-icon title="JSON 结构化导入使用独立向导，支持树形路径选择与预览" />
        <el-button type="primary" style="margin-top: 12px" @click="openJsonWizard">打开 JSON 导入向导</el-button>
      </el-tab-pane>
      <el-tab-pane label="批量 SQL 文件" name="batch">
        <el-upload
          drag
          multiple
          :auto-upload="false"
          :limit="10"
          accept=".sql"
          :on-change="onBatchChange"
          :on-remove="onBatchRemove"
          :on-exceed="onBatchExceed"
          :file-list="batchFileList"
        >
          <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
          <div class="el-upload__text">拖拽 <strong>.sql</strong> 到此处，或 <em>点击选择</em>（最多 10 个）</div>
        </el-upload>
        <el-form label-width="120px" style="margin-top: 12px">
          <el-form-item label="AI 增强解析">
            <el-switch v-model="enableAi" active-text="启用" inactive-text="禁用" />
          </el-form-item>
        </el-form>
        <el-alert type="info" :closable="false" show-icon title="提交后请在侧栏「流程跟踪」查看各文件的分析进度与子任务详情" />
        <ImportPreflightCard v-if="batchPreflight" :result="batchPreflight" />
      </el-tab-pane>
    </el-tabs>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button v-if="activeTab === 'sql'" type="primary" :loading="submitting" @click="submitSql">
        {{ submitting ? '提交中...' : '开始分析' }}
      </el-button>
      <el-button v-if="activeTab === 'excel'" type="primary" :loading="importing" :disabled="!excelFile" @click="submitExcel">
        {{ importing ? '导入中...' : '开始导入' }}
      </el-button>
      <el-button
        v-if="activeTab === 'batch'"
        type="primary"
        :loading="batchImporting"
        :disabled="!batchFileList.length"
        @click="submitBatch"
      >
        {{ batchImporting ? '提交中...' : '开始导入' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { batchAnalyze, importExcelLineage, importSqlFile } from '../../api/lineage'
import { importPreflight } from '../../api/ai'
import ImportPreflightCard from './ImportPreflightCard.vue'
import { notifyFlowTrackingSubmitted } from '../../shared/flowTrackingHint'

const props = defineProps({
  visible: { type: Boolean, default: false }
})
const emit = defineEmits(['update:visible', 'success', 'open-json'])

const router = useRouter()
const activeTab = ref('sql')
const sqlText = ref('')
const submitting = ref(false)
const excelFile = ref(null)
const importing = ref(false)
const batchFileList = ref([])
const batchImporting = ref(false)
const enableAi = ref(true)
const preflightLoading = ref(false)
const preflightResult = ref(null)
const batchPreflight = ref(null)
const strictMode = ref(false)

const dialogVisible = computed({
  get: () => props.visible,
  set: (v) => emit('update:visible', v)
})

watch(() => props.visible, (v) => { if (v) activeTab.value = 'sql' })

function onExcelChange(file) {
  excelFile.value = file?.raw || null
}

function onBatchChange(_file, files) {
  batchFileList.value = files
  batchPreflight.value = null
  if (files.length === 1 && files[0]?.raw) {
    readFilePreview(files[0].raw).then(content => runPreflight(files[0].name, content, 'batch'))
  }
}

async function readFilePreview(file) {
  const text = await file.text()
  return text.length > 8000 ? text.slice(0, 8000) : text
}

async function runPreflight(fileName, content, target = 'sql') {
  if (!content?.trim()) {
    ElMessage.warning('无内容可预检')
    return
  }
  preflightLoading.value = true
  try {
    const res = await importPreflight({ fileName, content, strictMode: strictMode.value })
    if (target === 'batch') {
      batchPreflight.value = res
    } else {
      preflightResult.value = res
    }
  } catch (e) {
    ElMessage.error(e?.message || '预检失败')
  } finally {
    preflightLoading.value = false
  }
}

function onBatchRemove(_file, files) {
  batchFileList.value = files
}

function onBatchExceed() {
  ElMessage.warning('最多同时上传 10 个文件')
}

async function submitSql() {
  if (!sqlText.value.trim()) {
    ElMessage.warning('请输入 SQL')
    return
  }
  submitting.value = true
  try {
    const res = await batchAnalyze([sqlText.value.trim()], '单条SQL分析')
    notifyFlowTrackingSubmitted(router, res?.taskId)
    emit('success')
    dialogVisible.value = false
  } catch (e) {
    ElMessage.error(e?.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

async function submitExcel() {
  if (!excelFile.value) return
  importing.value = true
  try {
    const res = await importExcelLineage(excelFile.value, 'import_table', '', 0)
    notifyFlowTrackingSubmitted(router, res?.taskId)
    emit('success')
    dialogVisible.value = false
  } catch (e) {
    ElMessage.error(e?.message || '导入失败')
  } finally {
    importing.value = false
  }
}

async function submitBatch() {
  if (!batchFileList.value.length) return
  batchImporting.value = true
  let lastTaskId = ''
  let successCount = 0
  try {
    for (const file of batchFileList.value) {
      const res = await importSqlFile(file.raw, enableAi.value)
      if (res?.taskId) {
        lastTaskId = res.taskId
        successCount++
      }
    }
    if (successCount > 0) {
      ElMessage.success(`已提交 ${successCount} 个文件，请在流程跟踪查看进度`)
      notifyFlowTrackingSubmitted(router, lastTaskId)
      emit('success')
      dialogVisible.value = false
    }
  } catch (e) {
    ElMessage.error(e?.message || '批量导入失败')
  } finally {
    batchImporting.value = false
  }
}

function openJsonWizard() {
  dialogVisible.value = false
  emit('open-json')
}

function resetAll() {
  sqlText.value = ''
  excelFile.value = null
  batchFileList.value = []
  enableAi.value = true
  activeTab.value = 'sql'
  preflightResult.value = null
  batchPreflight.value = null
  strictMode.value = false
}
</script>

<style scoped>
.hint { margin-top: 8px; font-size: 12px; color: #909399; }
.preflight-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 8px;
}
</style>
