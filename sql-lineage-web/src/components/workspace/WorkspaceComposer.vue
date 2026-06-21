<template>
  <div class="agent-composer workspace-composer">
    <div v-if="analysisId" class="agent-composer__chips">
      <el-tag size="small" type="info" closable @close="emit('clear-analysis')">
        分析 #{{ analysisId }}
      </el-tag>
    </div>

    <div
      class="agent-composer__box"
      :class="{ 'is-focused': focused, 'is-disabled': busy }"
    >
      <textarea
        ref="textareaRef"
        v-model="inputText"
        class="agent-composer__input"
        :placeholder="placeholder"
        :disabled="busy"
        rows="1"
        @focus="focused = true"
        @blur="onBlur"
        @input="onInput"
        @keydown="onKeydown"
      />

      <ul v-if="mentionOpen && filteredMentions.length" class="agent-composer__menu" role="listbox">
        <li
          v-for="(item, idx) in filteredMentions"
          :key="item.key"
          class="agent-composer__menu-item"
          :class="{ 'is-active': idx === mentionIndex }"
          role="option"
          @mousedown.prevent="applyMention(item)"
        >
          <span class="agent-composer__menu-label">{{ item.label }}</span>
          <span class="agent-composer__menu-hint">{{ item.hint }}</span>
        </li>
      </ul>

      <div class="agent-composer__toolbar">
        <div class="agent-composer__modes">
          <button
            v-for="opt in sceneOptions"
            :key="opt.value"
            type="button"
            class="agent-composer__mode"
            :class="{ 'is-active': sceneMode === opt.value }"
            @click="emit('update:sceneMode', opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>

        <div class="agent-composer__toolbar-right">
          <slot name="context-actions" />

          <el-dropdown
            v-if="activeModels.length"
            trigger="click"
            placement="top-end"
            @command="onModelSelect"
          >
            <button type="button" class="agent-composer__model" :disabled="busy">
              <span class="agent-composer__model-name">{{ selectedModelLabel }}</span>
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item
                  v-for="model in activeModels"
                  :key="model.id"
                  :command="model.id"
                >
                  {{ model.modelName }}
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>

          <button
            v-if="isAnalyzeMode"
            type="button"
            class="agent-composer__analyze"
            :disabled="busy || !inputText.trim()"
            @click="onSubmitAnalyze"
          >
            提交分析
          </button>

          <button
            v-if="busy"
            type="button"
            class="agent-composer__stop"
            aria-label="停止生成"
            @click="emit('stop')"
          >
            停止
          </button>

          <button
            v-else
            type="button"
            class="agent-composer__send"
            :disabled="!inputText.trim()"
            :aria-label="isAnalyzeMode ? '提交' : '发送'"
            @click="isAnalyzeMode && looksLikeSql(inputText) ? onSubmitAnalyze() : onSendChat()"
          >
            <el-icon><Top /></el-icon>
          </button>
        </div>
      </div>
    </div>

    <p class="agent-composer__hint">
      {{ enterHint }} · <kbd>/</kbd> 指令 · <kbd>@</kbd> 引用上下文
      <span v-if="busy" class="agent-composer__hint-busy">· 生成中，点击「停止」可中断</span>
      <span v-if="activeHint" class="agent-composer__hint-mode">· {{ activeHint }}</span>
    </p>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { ArrowDown, Top } from '@element-plus/icons-vue'
import {
  SCENE_MODE_OPTIONS,
  WorkspaceSceneMode,
  WORKSPACE_SLASH_COMMANDS,
  applySlashCommand,
  parseAnalysisMention,
  looksLikeSql
} from '../../shared/enums/workspaceSceneMode'

const props = defineProps({
  sceneMode: { type: String, default: WorkspaceSceneMode.CHAT },
  activeModels: { type: Array, default: () => [] },
  selectedModelId: { type: Number, default: null },
  analysisId: { type: [Number, String], default: null },
  busy: { type: Boolean, default: false },
  /** Enter 是否发送（false 时 Enter 仅换行） */
  enterToSubmit: { type: Boolean, default: false },
  /** 最近分析记录（@ 引用候选项） */
  recentAnalyses: { type: Array, default: () => [] },
  /** 当前跟踪任务 ID */
  activeTaskId: { type: String, default: null }
})

const emit = defineEmits([
  'update:sceneMode',
  'update:selectedModelId',
  'send-chat',
  'submit-analyze',
  'bind-analysis',
  'clear-analysis',
  'stop'
])

const sceneOptions = SCENE_MODE_OPTIONS
const inputText = ref('')
const textareaRef = ref(null)
const focused = ref(false)
const mentionOpen = ref(false)
const mentionTrigger = ref('')
const mentionQuery = ref('')
const mentionStart = ref(0)
const mentionIndex = ref(0)

const isAnalyzeMode = computed(() => props.sceneMode === WorkspaceSceneMode.ANALYZE_SQL)
const activeHint = computed(() => sceneOptions.find(o => o.value === props.sceneMode)?.hint || '')
const enterHint = computed(() =>
  props.enterToSubmit
    ? 'Enter 发送 · Shift+Enter 换行'
    : 'Enter 换行 · 点击发送按钮提交'
)
const placeholder = computed(() =>
  isAnalyzeMode.value
    ? props.enterToSubmit
      ? '粘贴 SQL，Enter 或点击「提交分析」创建异步血缘任务…'
      : '粘贴 SQL，点击「提交分析」创建异步血缘任务…'
    : '描述问题，或输入 / 选择指令、@ 引用分析上下文…'
)

const selectedModelLabel = computed(() => {
  const current = props.activeModels.find(m => m.id === props.selectedModelId)
  return current?.modelName || '选择模型'
})

/** @ 引用候选项 */
const atMentionItems = computed(() => {
  const items = []

  if (props.activeTaskId) {
    items.push({
      key: `task-${props.activeTaskId}`,
      trigger: '@',
      label: '当前任务',
      hint: props.activeTaskId,
      insert: `@task:${props.activeTaskId}`
    })
  }

  const draft = inputText.value.trim()
  if (draft && looksLikeSql(draft)) {
    items.push({
      key: 'at-sql-draft',
      trigger: '@',
      label: '输入框 SQL',
      hint: '引用当前输入的 SQL',
      insert: '@sql',
      attachSql: draft
    })
  }

  for (const row of props.recentAnalyses) {
    const id = row.id
    const summary = (row.summary || row.taskId || '').toString()
    items.push({
      key: `at-analysis-${id}`,
      trigger: '@',
      label: `#${id} ${summary.slice(0, 28)}`,
      hint: row.sqlType ? `${row.sqlType} · 含 SQL 上下文` : '分析记录',
      insert: `#${id}`,
      bindAnalysisId: Number(id),
      attachSql: row.originalSql || row.sqlText || row.summary || ''
    })
  }

  items.push({
    key: 'at-analysis',
    trigger: '@',
    label: '分析记录 ID',
    hint: '手动输入 #分析ID',
    insert: '#'
  })

  if (props.analysisId) {
    items.unshift({
      key: `at-current-${props.analysisId}`,
      trigger: '@',
      label: `当前分析 #${props.analysisId}`,
      hint: '绑定已选分析',
      insert: `#${props.analysisId}`,
      bindAnalysisId: Number(props.analysisId)
    })
  }

  return items
})

/** / 指令候选项 */
const slashMentionItems = computed(() =>
  WORKSPACE_SLASH_COMMANDS.map(cmd => ({
    key: cmd.command,
    trigger: '/',
    label: cmd.command,
    hint: cmd.label,
    insert: `${cmd.command} `,
    mode: cmd.mode
  }))
)

const filteredMentions = computed(() => {
  const pool = mentionTrigger.value === '@' ? atMentionItems.value : slashMentionItems.value
  const q = mentionQuery.value.toLowerCase()
  if (!q) return pool
  return pool.filter(item =>
    item.label.toLowerCase().includes(q) || item.hint.toLowerCase().includes(q)
  )
})

watch(filteredMentions, (list) => {
  if (mentionIndex.value >= list.length) {
    mentionIndex.value = 0
  }
})

function onModelSelect(modelId) {
  emit('update:selectedModelId', modelId)
}

function adjustHeight() {
  const el = textareaRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, 240)}px`
}

function detectMention() {
  const el = textareaRef.value
  if (!el) {
    mentionOpen.value = false
    return
  }
  const cursor = el.selectionStart ?? inputText.value.length
  const before = inputText.value.slice(0, cursor)
  const match = before.match(/(?:^|\s)([/@])([^\s]*)$/)
  if (!match) {
    mentionOpen.value = false
    return
  }
  mentionTrigger.value = match[1]
  mentionQuery.value = match[2]
  mentionStart.value = cursor - match[2].length - 1
  mentionOpen.value = true
  mentionIndex.value = 0
}

function onInput() {
  adjustHeight()
  detectMention()
}

function onBlur() {
  focused.value = false
  window.setTimeout(() => {
    mentionOpen.value = false
  }, 120)
}

function applyMention(item) {
  const el = textareaRef.value
  if (!el) return
  const cursor = el.selectionStart ?? inputText.value.length
  const before = inputText.value.slice(0, mentionStart.value)
  const after = inputText.value.slice(cursor)
  let insertText = item.insert
  if (item.attachSql) {
    const sqlSnippet = String(item.attachSql).trim().slice(0, 4000)
    insertText = `${item.insert}\n\n\`\`\`sql\n${sqlSnippet}\n\`\`\``
  }
  inputText.value = `${before}${insertText}${after}`
  if (item.mode) {
    emit('update:sceneMode', item.mode)
  }
  if (item.bindAnalysisId != null) {
    emit('bind-analysis', item.bindAnalysisId)
  }
  mentionOpen.value = false
  nextTick(() => {
    const pos = before.length + insertText.length
    el.focus()
    el.setSelectionRange(pos, pos)
    adjustHeight()
  })
}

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
  nextTick(adjustHeight)
}

function onSubmitAnalyze() {
  const text = prepareText()
  if (!text) return
  if (!looksLikeSql(text) && !isAnalyzeMode.value) {
    emit('send-chat', text)
    inputText.value = ''
    nextTick(adjustHeight)
    return
  }
  emit('submit-analyze', text)
  inputText.value = ''
  nextTick(adjustHeight)
}

function onKeydown(e) {
  if (mentionOpen.value && filteredMentions.value.length) {
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      mentionIndex.value = (mentionIndex.value + 1) % filteredMentions.value.length
      return
    }
    if (e.key === 'ArrowUp') {
      e.preventDefault()
      mentionIndex.value =
        (mentionIndex.value - 1 + filteredMentions.value.length) % filteredMentions.value.length
      return
    }
    if (e.key === 'Enter' || e.key === 'Tab') {
      e.preventDefault()
      applyMention(filteredMentions.value[mentionIndex.value])
      return
    }
    if (e.key === 'Escape') {
      e.preventDefault()
      mentionOpen.value = false
      return
    }
  }

  if (props.enterToSubmit && e.key === 'Enter' && !e.shiftKey) {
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
  nextTick(() => {
    adjustHeight()
    textareaRef.value?.focus()
  })
}

defineExpose({ insertShortcut })

onMounted(() => {
  nextTick(adjustHeight)
})
</script>

<style scoped>
.agent-composer {
  flex-shrink: 0;
  padding: 12px 16px 10px;
  background: var(--color-bg-page, #f7f8fa);
  border-top: 1px solid var(--color-border-light, #e8eaed);
}

.agent-composer__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}

.agent-composer__box {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 0;
  background: var(--color-bg-primary, #fff);
  border-radius: var(--radius-md, 6px);
  border: 1px solid var(--color-border-light, #e8eaed);
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
  transition: border-color 150ms var(--ease-out), box-shadow 150ms var(--ease-out);
}

.agent-composer__box.is-focused {
  border-color: rgba(59, 130, 246, 0.45);
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.08);
}

.agent-composer__box.is-disabled {
  opacity: 0.72;
}

.agent-composer__input {
  width: 100%;
  min-height: 88px;
  max-height: 240px;
  padding: 14px 16px 8px;
  border: none;
  outline: none;
  resize: none;
  background: transparent;
  color: var(--color-text-primary, #303133);
  font-size: var(--font-body, 14px);
  font-weight: var(--font-body-weight, 400);
  line-height: 1.55;
  font-family: inherit;
}

.agent-composer__input::placeholder {
  color: var(--color-text-muted, #909399);
}

.agent-composer__menu {
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: calc(100% - 8px);
  margin: 0 0 8px;
  padding: 4px;
  list-style: none;
  background: var(--color-bg-primary, #fff);
  border: 1px solid var(--color-border-light, #e8eaed);
  border-radius: var(--radius-md, 6px);
  box-shadow: var(--shadow-overlay, 0 8px 24px rgba(15, 23, 42, 0.08));
  max-height: 220px;
  overflow-y: auto;
  z-index: 20;
}

.agent-composer__menu-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 10px;
  border-radius: var(--radius-sm, 4px);
  cursor: pointer;
  transition: background-color 150ms var(--ease-out);
}

.agent-composer__menu-item.is-active,
.agent-composer__menu-item:hover {
  background: rgba(59, 130, 246, 0.06);
}

.agent-composer__menu-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--color-text-primary, #303133);
}

.agent-composer__menu-hint {
  font-size: 12px;
  color: var(--color-text-secondary, #606266);
}

.agent-composer__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 10px 10px;
  border-top: 1px solid var(--color-border-light, #e8eaed);
}

.agent-composer__modes {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.agent-composer__mode {
  border: none;
  background: transparent;
  color: var(--color-text-secondary, #606266);
  font-size: 12px;
  line-height: 1;
  padding: 6px 10px;
  border-radius: var(--radius-sm, 4px);
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), color 150ms var(--ease-out),
    transform 160ms var(--ease-out);
}

.agent-composer__mode:hover {
  background: rgba(15, 23, 42, 0.04);
  color: var(--color-text-primary, #303133);
}

.agent-composer__mode.is-active {
  background: rgba(59, 130, 246, 0.08);
  color: var(--color-accent, #3b82f6);
  font-weight: 500;
}

.agent-composer__mode:active:not(:disabled) {
  transform: scale(0.97);
}

.agent-composer__toolbar-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.agent-composer__model {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 160px;
  height: 30px;
  padding: 0 10px;
  border: 1px solid var(--color-border-light, #e8eaed);
  border-radius: var(--radius-sm, 4px);
  background: var(--color-bg-page, #f7f8fa);
  color: var(--color-text-primary, #303133);
  font-size: 12px;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), border-color 150ms var(--ease-out),
    transform 160ms var(--ease-out);
}

.agent-composer__model-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.agent-composer__model:active:not(:disabled) {
  transform: scale(0.97);
}

.agent-composer__analyze {
  height: 30px;
  padding: 0 12px;
  border: none;
  border-radius: var(--radius-sm, 4px);
  background: rgba(16, 185, 129, 0.12);
  color: #059669;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), transform 160ms var(--ease-out);
}

.agent-composer__analyze:active:not(:disabled) {
  transform: scale(0.97);
}

.agent-composer__send {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 999px;
  background: var(--color-accent, #3b82f6);
  color: #fff;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), transform 160ms var(--ease-out),
    opacity 150ms var(--ease-out);
}

.agent-composer__send:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.agent-composer__send:not(:disabled):hover {
  background: #2563eb;
}

.agent-composer__send:not(:disabled):active {
  transform: scale(0.97);
}

.agent-composer__stop {
  height: 32px;
  padding: 0 14px;
  border: 1px solid rgba(239, 68, 68, 0.35);
  border-radius: var(--radius-sm, 4px);
  background: rgba(239, 68, 68, 0.08);
  color: #dc2626;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), border-color 150ms var(--ease-out),
    transform 160ms var(--ease-out);
}

.agent-composer__stop:hover {
  background: rgba(239, 68, 68, 0.14);
  border-color: rgba(239, 68, 68, 0.5);
}

.agent-composer__stop:active {
  transform: scale(0.97);
}

.agent-composer__hint {
  margin: 8px 2px 0;
  font-size: var(--font-hint, 12px);
  color: var(--color-text-muted, #909399);
  line-height: 1.45;
}

.agent-composer__hint kbd {
  display: inline-block;
  padding: 0 4px;
  border-radius: 3px;
  background: rgba(15, 23, 42, 0.06);
  font-size: 11px;
  font-family: inherit;
}

.agent-composer__hint-mode {
  color: var(--color-text-secondary, #606266);
}

.agent-composer__hint-busy {
  color: #dc2626;
}

@media (prefers-reduced-motion: reduce) {
  .agent-composer__box,
  .agent-composer__mode,
  .agent-composer__model,
  .agent-composer__analyze,
  .agent-composer__send,
  .agent-composer__stop,
  .agent-composer__menu-item {
    transition: none;
  }
}
</style>
