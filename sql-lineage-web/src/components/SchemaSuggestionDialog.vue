<template>
  <el-dialog
    v-model="visible"
    title="AI 智能表识别"
    width="700px"
    :close-on-click-modal="false"
  >
    <div v-if="loading" style="text-align: center; padding: 40px">
      <el-icon class="is-loading" :size="32"><Loading /></el-icon>
      <p style="margin-top: 12px; color: #909399">AI 正在分析 SQL 中涉及的未知表...</p>
    </div>

    <template v-else-if="error">
      <el-alert :title="error" type="error" show-icon />
    </template>

    <template v-else-if="result && result.unknownTables && result.unknownTables.length === 0">
      <el-alert title="未发现未知表，SQL 中涉及的所有表均已存在于元数据中" type="success" show-icon />
      <el-alert
        v-if="result.metadataOnlyTables && result.metadataOnlyTables.length"
        type="info"
        show-icon
        :closable="false"
        style="margin-top: 12px"
        :title="`其中 ${result.metadataOnlyTables.length} 张表已在数据源元数据树中同步（如 ${result.metadataOnlyTables.slice(0, 3).join('、')}），无需 AI 建模。`"
      />
    </template>

    <template v-else-if="result">
      <p style="margin-bottom: 12px; color: #606266">
        SQL 中发现 <strong>{{ result.unknownTables.length }}</strong> 个未知表，AI 已生成建议 schema：
      </p>

      <div v-for="(suggestion, idx) in result.suggestions" :key="idx" style="margin-bottom: 16px; border: 1px solid #e4e7ed; border-radius: 6px; padding: 14px">
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px">
          <strong style="font-size: 15px; color: #303133">
            <el-tag size="small" type="warning" effect="plain" style="margin-right: 6px">未知表</el-tag>
            {{ suggestion.tableName }}
          </strong>
          <span style="font-size: 12px; color: #909399">{{ suggestion.inferredPurpose }}</span>
        </div>

        <el-table :data="suggestion.columns" size="small" stripe style="width: 100%">
          <el-table-column prop="columnName" label="列名" :min-width="120" show-overflow-tooltip />
          <el-table-column prop="inferredType" label="推断类型" width="140" />
          <el-table-column label="校验" width="88">
            <template #default="{ row }">
              <el-tooltip v-if="row.validationStatus === 'CONFLICT'" content="列名未出现在 Parser 结果中，请二次确认">
                <el-tag size="small" type="danger">冲突</el-tag>
              </el-tooltip>
              <el-tooltip v-else-if="row.validationStatus === 'WARN'" content="与已有元数据类型不一致">
                <el-tag size="small" type="warning">警告</el-tag>
              </el-tooltip>
              <el-tag v-else size="small" type="success">正常</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="主键" width="64">
            <template #default="{ row }">
              <el-tag v-if="row.primaryKey" size="small" type="danger">PK</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="foreignKeyRef" label="外键引用" min-width="140" />
        </el-table>

        <div style="margin-top: 10px; display: flex; gap: 8px; justify-content: flex-end">
          <el-button size="small" type="primary" @click="handleConfirm(suggestion.tableName)">确认创建</el-button>
          <el-button size="small" @click="handleIgnore(suggestion.tableName)">忽略</el-button>
        </div>
      </div>

      <div style="display: flex; gap: 12px; justify-content: center; margin-top: 16px; padding-top: 12px; border-top: 1px solid #e4e7ed">
        <el-button type="primary" @click="handleConfirmAll">全部确认</el-button>
        <el-button @click="handleIgnoreAll">全部忽略</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Loading } from '@element-plus/icons-vue'
import { suggestSchema, confirmSchema, ignoreSchema } from '../api/ai'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  analysisId: { type: Number, default: null }
})
const emit = defineEmits(['update:modelValue'])

const visible = ref(false)
const loading = ref(false)
const error = ref('')
const result = ref(null)

watch(() => props.modelValue, (val) => {
  visible.value = val
  if (val && props.analysisId) {
    loadSuggestions()
  }
})

watch(visible, (val) => {
  if (!val) {
    result.value = null
    error.value = ''
  }
  emit('update:modelValue', val)
})

async function loadSuggestions() {
  loading.value = true
  error.value = ''
  try {
    const data = await suggestSchema(props.analysisId)
    result.value = data
  } catch (e) {
    error.value = e.message || 'AI 分析失败'
  } finally {
    loading.value = false
  }
}

async function handleConfirm(tableName) {
  const suggestion = result.value.suggestions.find(s => s.tableName === tableName)
  if (!suggestion) return
  try {
    await confirmSchema(props.analysisId, tableName, JSON.stringify(suggestion.columns))
    ElMessage.success(`表 ${tableName} 已创建基线元数据`)
    result.value.suggestions = result.value.suggestions.filter(s => s.tableName !== tableName)
  } catch (e) {
    ElMessage.error(e.message || '确认失败')
  }
}

async function handleIgnore(tableName) {
  try {
    await ignoreSchema(props.analysisId, tableName)
    ElMessage.info(`已忽略 ${tableName}`)
    result.value.suggestions = result.value.suggestions.filter(s => s.tableName !== tableName)
  } catch (e) {
    ElMessage.error(e.message || '忽略失败')
  }
}

async function handleConfirmAll() {
  const allTableNames = [...result.value.suggestions.map(s => s.tableName)]
  for (const tableName of allTableNames) {
    await handleConfirm(tableName)
  }
}

async function handleIgnoreAll() {
  const allTableNames = [...result.value.suggestions.map(s => s.tableName)]
  for (const tableName of allTableNames) {
    await handleIgnore(tableName)
  }
}
</script>
