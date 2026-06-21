<template>
  <aside class="audit-copilot" v-loading="loading">
    <el-collapse v-model="expanded">
      <el-collapse-item name="copilot">
        <template #title>
          <span class="audit-copilot__title">审核 Copilot</span>
          <el-tag v-if="result" size="small" :type="suggestionTag(result.suggestion)" class="audit-copilot__badge">
            {{ suggestionLabel(result.suggestion) }}
          </el-tag>
        </template>
        <div class="audit-copilot__body">
          <div class="audit-copilot__actions">
            <el-button text size="small" :loading="loading" @click.stop="loadCopilot">刷新建议</el-button>
          </div>
          <template v-if="loadError">
            <el-alert type="error" :closable="false" show-icon :title="loadError" />
          </template>
          <template v-else-if="result">
            <p class="audit-copilot__summary">{{ result.conflictSummary }}</p>
            <div v-if="result.reasons?.length" class="audit-copilot__section">
              <div class="audit-copilot__label">建议理由</div>
              <ul>
                <li v-for="(r, i) in result.reasons" :key="i">{{ r }}</li>
              </ul>
            </div>
            <div v-if="result.citations?.length" class="audit-copilot__section">
              <div class="audit-copilot__label">引用字段</div>
              <el-tag v-for="(c, i) in result.citations" :key="i" size="small" style="margin: 2px 4px 2px 0">{{ c }}</el-tag>
            </div>
            <el-alert type="info" :closable="false" show-icon title="Copilot 仅提供建议，不会自动变更审核状态" />
          </template>
          <el-empty v-else-if="!loading" description="暂无 Copilot 建议，点击刷新" :image-size="56" />
        </div>
      </el-collapse-item>
    </el-collapse>
  </aside>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  fetchAuditCopilot,
  AuditCopilotSuggestion,
  type AuditCopilotResult,
  type AuditCopilotSuggestion as SuggestionType
} from '../../api/ai'

const props = defineProps<{ analysisId: number | string | null | undefined }>()

const loading = ref(false)
const result = ref<AuditCopilotResult | null>(null)
const loadError = ref('')
const expanded = ref(['copilot'])

function suggestionLabel(s: SuggestionType) {
  return {
    [AuditCopilotSuggestion.APPROVE]: '建议通过',
    [AuditCopilotSuggestion.REJECT]: '建议驳回',
    [AuditCopilotSuggestion.REVIEW]: '建议复核'
  }[s] || s
}

function suggestionTag(s: SuggestionType) {
  return {
    [AuditCopilotSuggestion.APPROVE]: 'success',
    [AuditCopilotSuggestion.REJECT]: 'danger',
    [AuditCopilotSuggestion.REVIEW]: 'warning'
  }[s] || 'info'
}

async function loadCopilot() {
  const id = props.analysisId
  if (id == null || id === '') {
    loadError.value = '分析 ID 无效'
    return
  }
  loading.value = true
  loadError.value = ''
  try {
    result.value = await fetchAuditCopilot(id)
  } catch (e: unknown) {
    result.value = null
    const msg = e instanceof Error ? e.message : 'Copilot 加载失败'
    loadError.value = msg
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

watch(() => props.analysisId, () => {
  result.value = null
  loadError.value = ''
  if (props.analysisId != null && props.analysisId !== '') {
    loadCopilot()
  }
}, { immediate: true })
</script>

<style scoped>
.audit-copilot {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
  height: 100%;
  overflow: auto;
}

.audit-copilot :deep(.el-collapse) {
  border: none;
}

.audit-copilot :deep(.el-collapse-item__header) {
  padding: 0 12px;
  font-weight: 600;
  height: 44px;
}

.audit-copilot :deep(.el-collapse-item__wrap) {
  border-bottom: none;
}

.audit-copilot__title {
  font-size: 14px;
  font-weight: 600;
  margin-right: 8px;
}

.audit-copilot__badge {
  vertical-align: middle;
}

.audit-copilot__body {
  padding: 0 12px 12px;
}

.audit-copilot__actions {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 8px;
}

.audit-copilot__summary {
  margin: 0 0 10px;
  font-size: 13px;
  line-height: 1.5;
  color: var(--el-text-color-regular);
}

.audit-copilot__section {
  margin-bottom: 12px;
}

.audit-copilot__label {
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 4px;
  color: var(--el-text-color-secondary);
}

.audit-copilot__section ul {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
}
</style>
