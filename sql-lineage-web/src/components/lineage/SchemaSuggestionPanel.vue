<template>
  <div class="schema-suggestion-panel">
    <div class="schema-toolbar">
      <span v-if="result?.lastModeledAt" class="schema-meta">
        上次建模：{{ formatTime(result.lastModeledAt) }}
        <el-tag v-if="result.cached" size="small" type="info" effect="plain">缓存</el-tag>
      </span>
      <span v-if="statusHint" class="schema-status-hint">{{ statusHint }}</span>
    </div>

    <div class="schema-body" v-loading="loading">
      <template v-if="error">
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

      <template v-else-if="result && (!result.suggestions || result.suggestions.length === 0)">
        <el-empty description="暂无建模结果，请点击右下角「重新建模」调用 AI 分析" :image-size="72" />
        <p v-if="result.unknownTables?.length" class="schema-idle-hint">
          发现 {{ result.unknownTables.length }} 个未知表：{{ result.unknownTables.join('、') }}
        </p>
      </template>

      <template v-else-if="result">
        <p class="schema-intro">
          SQL 中发现 <strong>{{ result.unknownTables.length }}</strong> 个未知表，以下为 schema 建议：
        </p>

        <div
          v-for="(suggestion, idx) in result.suggestions"
          :key="idx"
          class="suggestion-card"
        >
          <div class="suggestion-card__header">
            <strong>
              <el-tag size="small" type="warning" effect="plain" style="margin-right: 6px">未知表</el-tag>
              {{ suggestion.tableName }}
            </strong>
            <span class="suggestion-purpose">{{ suggestion.inferredPurpose }}</span>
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
            <el-table-column prop="foreignKeyRef" label="外键引用" min-width="140" show-overflow-tooltip />
          </el-table>
        </div>
      </template>
    </div>

    <div class="schema-footer">
      <el-button size="small" :loading="forceLoading" @click="handleRemodel">重新建模</el-button>
      <el-button
        v-if="hasSuggestions"
        size="small"
        type="primary"
        @click="handleConfirmAll"
      >
        全部确认
      </el-button>
      <el-button
        v-if="hasSuggestions"
        size="small"
        @click="handleIgnoreAll"
      >
        全部忽略
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { suggestSchema, confirmSchema, ignoreSchema } from '../../api/ai'
import { formatTime } from '../../shared/utils'

const props = defineProps({
  analysisId: { type: Number, default: null },
  /** 父组件 Tab 是否激活 */
  active: { type: Boolean, default: false }
})

const loading = ref(false)
const forceLoading = ref(false)
const error = ref('')
const result = ref(null)
const cacheLoaded = ref(false)

const hasSuggestions = computed(() => (result.value?.suggestions?.length || 0) > 0)

const statusHint = computed(() => {
  if (!result.value) return ''
  if (result.value.cached) return '展示上次建模缓存，未调用 AI'
  if (result.value.suggestions?.length) return '已加载建模结果'
  if (result.value.unknownTables?.length) return '存在未知表，可点击重新建模'
  return ''
})

async function loadCache() {
  if (!props.analysisId) return
  loading.value = true
  error.value = ''
  try {
    const data = await suggestSchema(props.analysisId, false)
    result.value = data
    cacheLoaded.value = true
  } catch (e) {
    error.value = e.message || '加载建模缓存失败'
  } finally {
    loading.value = false
  }
}

async function handleRemodel() {
  if (!props.analysisId) return
  forceLoading.value = true
  error.value = ''
  try {
    const data = await suggestSchema(props.analysisId, true)
    result.value = data
    ElMessage.success('AI 建模完成')
  } catch (e) {
    error.value = e.message || 'AI 建模失败'
    ElMessage.error(error.value)
  } finally {
    forceLoading.value = false
  }
}

async function handleConfirm(tableName) {
  const suggestion = result.value.suggestions.find(s => s.tableName === tableName)
  if (!suggestion) return
  try {
    await confirmSchema(props.analysisId, tableName, JSON.stringify(suggestion.columns))
    ElMessage.success(`表 ${tableName} 已创建基线元数据`)
    result.value.suggestions = result.value.suggestions.filter(s => s.tableName !== tableName)
    result.value.unknownTables = result.value.unknownTables.filter(t => t !== tableName)
  } catch (e) {
    ElMessage.error(e.message || '确认失败')
  }
}

async function handleIgnore(tableName) {
  try {
    await ignoreSchema(props.analysisId, tableName)
    ElMessage.info(`已忽略 ${tableName}`)
    result.value.suggestions = result.value.suggestions.filter(s => s.tableName !== tableName)
    result.value.unknownTables = result.value.unknownTables.filter(t => t !== tableName)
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

watch(
  () => [props.active, props.analysisId],
  ([active, id]) => {
    if (active && id && !cacheLoaded.value) {
      loadCache()
    }
  },
  { immediate: true }
)

watch(
  () => props.analysisId,
  () => {
    cacheLoaded.value = false
    result.value = null
    if (props.active && props.analysisId) {
      loadCache()
    }
  }
)
</script>

<style scoped>
.schema-suggestion-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.schema-toolbar {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  min-height: 24px;
}

.schema-meta {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.schema-status-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.schema-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
}

.schema-intro {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.schema-idle-hint {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.suggestion-card {
  margin-bottom: 16px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  padding: 14px;
}

.suggestion-card__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
  gap: 8px;
  flex-wrap: wrap;
}

.suggestion-purpose {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.schema-footer {
  flex-shrink: 0;
  position: sticky;
  bottom: 0;
  z-index: 2;
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 10px 0 4px;
  border-top: 1px solid var(--el-border-color-lighter);
  background: var(--el-bg-color);
}
</style>
