<template>
  <el-dialog v-model="dialogVisible" title="导入分析" width="720px" destroy-on-close @closed="resetAll">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="单条 SQL" name="sql">
        <el-input v-model="sqlText" type="textarea" :rows="10" placeholder="请输入 SQL 语句..." />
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
        <el-alert type="info" :closable="false" show-icon title="批量 .sql 文件导入请前往「批量导入」页面，支持多文件队列与进度跟踪" />
        <el-button type="primary" style="margin-top: 12px" @click="goBatchImport">前往批量导入</el-button>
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
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { batchAnalyze, importExcelLineage } from '../../api/lineage'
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

const dialogVisible = computed({
  get: () => props.visible,
  set: (v) => emit('update:visible', v)
})

watch(() => props.visible, (v) => { if (v) activeTab.value = 'sql' })

function onExcelChange(file) {
  excelFile.value = file?.raw || null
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

function openJsonWizard() {
  dialogVisible.value = false
  emit('open-json')
}

function goBatchImport() {
  dialogVisible.value = false
  router.push('/import')
}

function resetAll() {
  sqlText.value = ''
  excelFile.value = null
  activeTab.value = 'sql'
}
</script>

<style scoped>
.hint { margin-top: 8px; font-size: 12px; color: #909399; }
</style>
