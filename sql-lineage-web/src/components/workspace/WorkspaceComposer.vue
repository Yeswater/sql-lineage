<template>
  <div class="workspace-composer">
    <div class="workspace-composer__modes">
      <el-check-tag
        v-for="opt in sceneOptions"
        :key="opt.value"
        :checked="sceneMode === opt.value"
        size="small"
        @click="emit('update:sceneMode', opt.value)"
      >
        {{ opt.label }}
      </el-check-tag>
      <span class="workspace-composer__mode-hint">{{ activeHint }}</span>
    </div>

    <div v-if="analysisId" class="workspace-composer__context">
      <el-tag size="small" type="info" closable @close="emit('clear-analysis')">
        分析 #{{ analysisId }} 上下文
      </el-tag>
    </div>

    <div class="workspace-composer__row">
      <el-select
        v-if="activeModels.length"
        :model-value="selectedModelId"
        placeholder="模型"
        size="small"
        style="width: 130px"
        clearable
        @update:model-value="emit('update:selectedModelId', $event)"
      />
      <el-input
        v-model="inputText"
        type="textarea"
        :rows="composerRows"
        :placeholder="placeholder"
        :disabled="busy"
        resize="none"
        @keydown="onKeydown"
      />
      <div class="workspace-composer__actions">
        <el-button
          v-if="isAnalyzeMode"
          type="success"
          :loading="busy"
          :disabled="!inputText.trim()"
          @click="onSubmitAnalyze"
        >
          提交分析
        </el-button>
        <el-button
          type="primary"
          :icon="Promotion"
          :loading="busy"
          :disabled="!inputText.trim()"
          @click="onSendChat"
        >
          发送
        </el-button>
      </div>
    </div>
    <div class="workspace-composer__footer">
      Enter 发送 · Shift+Enter 换行 · 支持 /trace /impact /explain · #123 绑定分析上下文
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { Promotion } from '@element-plus/icons-vue'
import {
  SCENE_MODE_OPTIONS,
  WorkspaceSceneMode,
  applySlashCommand,
  parseAnalysisMention,
  looksLikeSql
} from '../../shared/enums/workspaceSceneMode'

const props = defineProps({
  sceneMode: { type: String, default: WorkspaceSceneMode.CHAT },
  activeModels: { type: Array, default: () => [] },
  selectedModelId: { type: Number, default: null },
  analysisId: { type: [Number, String], default: null },
  busy: { type: Boolean, default: false }
})

const emit = defineEmits([
  'update:sceneMode',
  'update:selectedModelId',
  'send-chat',
  'submit-analyze',
  'bind-analysis',
  'clear-analysis'
])

const sceneOptions = SCENE_MODE_OPTIONS
const inputText = ref('')

const isAnalyzeMode = computed(() => props.sceneMode === WorkspaceSceneMode.ANALYZE_SQL)
const composerRows = computed(() => (isAnalyzeMode.value ? 4 : 2))
const activeHint = computed(() => sceneOptions.find(o => o.value === props.sceneMode)?.hint || '')
const placeholder = computed(() =>
  isAnalyzeMode.value
    ? '粘贴 SQL，点击「提交分析」创建异步血缘任务…'
    : '输入问题，或使用 /trace、/impact 快捷指令…'
)

function prepareText() {
  const slash = applySlashCommand(inputText.value)
  if (slash.mode) {
    emit('update:sceneMode', slash.mode)
  }
  const mention = parseAnalysisMention(slash.text)
  if (mention.analysisId != null) {
    emit('bind-analysis', mention.analysisId)
  }
  return mention.text
}

function onSendChat() {
  const text = prepareText()
  if (!text) return
  emit('send-chat', text)
  inputText.value = ''
}

function onSubmitAnalyze() {
  const text = prepareText()
  if (!text) return
  if (!looksLikeSql(text) && !isAnalyzeMode.value) {
    emit('send-chat', text)
    inputText.value = ''
    return
  }
  emit('submit-analyze', text)
  inputText.value = ''
}

function onKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    if (isAnalyzeMode.value && looksLikeSql(inputText.value)) {
      onSubmitAnalyze()
    } else {
      onSendChat()
    }
  }
}

/** 左栏快捷指令插入 */
function insertShortcut(text, mode) {
  if (mode) {
    emit('update:sceneMode', mode)
  }
  inputText.value = text
}

defineExpose({ insertShortcut })
</script>

<style scoped>
.workspace-composer {
  flex-shrink: 0;
  border-top: 1px solid var(--el-border-color-lighter);
  padding: 10px 12px;
  background: var(--el-bg-color);
}

.workspace-composer__modes {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
}

.workspace-composer__mode-hint {
  font-size: 11px;
  color: var(--el-text-color-placeholder);
  margin-left: 4px;
}

.workspace-composer__context {
  margin-bottom: 8px;
}

.workspace-composer__row {
  display: flex;
  gap: 8px;
  align-items: flex-end;
}

.workspace-composer__actions {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.workspace-composer__row :deep(.el-textarea__inner) {
  min-height: 52px !important;
  font-size: 13px;
}

.workspace-composer__footer {
  margin-top: 6px;
  font-size: 11px;
  color: var(--el-text-color-placeholder);
}
</style>
