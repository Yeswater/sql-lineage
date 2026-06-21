<template>
  <div class="workspace-chat">
    <div ref="messagesRef" v-loading="messagesLoading" class="workspace-chat__messages">
      <div v-if="!messages.length && !messagesLoading" class="workspace-chat__welcome">
        <el-icon :size="40" color="var(--el-color-primary)"><ChatDotRound /></el-icon>
        <h3>SQL 血缘分析助手</h3>
        <p class="workspace-chat__welcome-tip">您可以问我以下问题：</p>
        <div class="workspace-chat__suggestions">
          <div
            v-for="(item, idx) in suggestions"
            :key="idx"
            class="suggestion-item"
            @click="emit('send', item.text)"
          >
            <el-icon :size="14"><QuestionFilled /></el-icon>
            {{ item.label }}
          </div>
        </div>
      </div>

      <div
        v-for="(msg, idx) in messages"
        :key="idx"
        class="message"
        :class="msg.role"
      >
        <div class="message-avatar">
          <el-icon v-if="msg.role === 'assistant'" :size="16" color="var(--el-color-primary)">
            <ChatDotRound />
          </el-icon>
          <el-icon v-else :size="16" color="#fff"><User /></el-icon>
        </div>
        <div class="message-content">
          <div class="message-bubble" v-html="renderChatMarkdown(msg.content)" />
          <AgentToolCallCard
            v-for="(tc, tIdx) in msg.toolCalls || []"
            :key="tIdx"
            :tool-call="tc"
          />
        </div>
      </div>

      <div v-if="isThinking" class="message assistant">
        <div class="message-avatar">
          <el-icon :size="16" color="var(--el-color-primary)"><ChatDotRound /></el-icon>
        </div>
        <div class="message-content">
          <div class="message-bubble thinking">
            <span class="dot-pulse" />
          </div>
        </div>
      </div>
    </div>

    <div class="workspace-chat__input">
      <div v-if="analysisId" class="workspace-chat__context">
        <el-tag size="small" type="info" closable @close="emit('clear-analysis')">
          分析 #{{ analysisId }} 上下文
        </el-tag>
      </div>
      <div class="workspace-chat__input-row">
        <el-select
          v-if="activeModels.length"
          :model-value="selectedModelId"
          placeholder="模型"
          size="small"
          style="width: 140px"
          clearable
          @update:model-value="emit('update:selectedModelId', $event)"
        >
          <el-option
            v-for="m in activeModels"
            :key="m.id"
            :label="m.modelName"
            :value="m.id"
          />
        </el-select>
        <el-input
          :model-value="inputMessage"
          type="textarea"
          :rows="2"
          placeholder="输入您的问题，Enter 发送"
          :disabled="isThinking"
          resize="none"
          @update:model-value="inputMessage = $event"
          @keydown.enter.exact.prevent="onSend"
        />
        <el-button
          type="primary"
          :icon="Promotion"
          :loading="isThinking"
          :disabled="!inputMessage.trim()"
          @click="onSend"
        >
          发送
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ChatDotRound, QuestionFilled, User, Promotion } from '@element-plus/icons-vue'
import { renderChatMarkdown } from '../../utils/chatMarkdown'
import { WORKSPACE_CHAT_SUGGESTIONS } from '../../composables/useWorkspaceChat'
import AgentToolCallCard from './AgentToolCallCard.vue'

const props = defineProps({
  messages: { type: Array, default: () => [] },
  activeModels: { type: Array, default: () => [] },
  selectedModelId: { type: Number, default: null },
  analysisId: { type: [Number, String], default: null },
  isThinking: { type: Boolean, default: false },
  messagesLoading: { type: Boolean, default: false }
})

const emit = defineEmits(['send', 'update:selectedModelId', 'clear-analysis'])

const suggestions = WORKSPACE_CHAT_SUGGESTIONS
const inputMessage = ref('')
const messagesRef = ref(null)

watch(
  () => props.messages.length,
  () => {
    if (messagesRef.value) {
      messagesRef.value.scrollTop = messagesRef.value.scrollHeight
    }
  }
)

function onSend() {
  const text = inputMessage.value.trim()
  if (!text) {
    return
  }
  emit('send', text)
  inputMessage.value = ''
}

defineExpose({ messagesRef })
</script>

<style scoped>
.workspace-chat {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.workspace-chat__messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 12px 16px;
  background: var(--el-fill-color-light, #f5f7fa);
}

.workspace-chat__welcome {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 32px 16px;
  text-align: center;
}

.workspace-chat__welcome h3 {
  margin: 12px 0 8px;
  font-size: 16px;
}

.workspace-chat__welcome-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 12px;
}

.workspace-chat__suggestions {
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
  max-width: 360px;
}

.suggestion-item {
  display: flex;
  align-items: center;
  gap: 6px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color);
  border-radius: 8px;
  padding: 8px 12px;
  font-size: 12px;
  color: var(--el-color-primary);
  cursor: pointer;
}

.suggestion-item:hover {
  border-color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}

.message {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.message.user {
  flex-direction: row-reverse;
}

.message-avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.message.assistant .message-avatar {
  background: var(--el-color-primary-light-9);
}

.message.user .message-avatar {
  background: var(--el-color-primary);
}

.message-bubble {
  max-width: min(520px, 85%);
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
}

.message.assistant .message-bubble {
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
}

.message.user .message-bubble {
  background: var(--el-color-primary);
  color: #fff;
}

.message-bubble :deep(pre) {
  background: var(--el-fill-color);
  padding: 8px;
  border-radius: 4px;
  font-size: 11px;
  overflow-x: auto;
}

.message-bubble.thinking {
  padding: 12px;
}

.dot-pulse {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--el-color-primary);
  animation: pulse 1.2s ease-in-out infinite;
}

@keyframes pulse {
  0%,
  100% {
    opacity: 0.3;
    transform: scale(0.8);
  }
  50% {
    opacity: 1;
    transform: scale(1.2);
  }
}

.workspace-chat__input {
  flex-shrink: 0;
  border-top: 1px solid var(--el-border-color-lighter);
  padding: 10px 12px;
  background: var(--el-bg-color);
}

.workspace-chat__context {
  margin-bottom: 8px;
}

.workspace-chat__input-row {
  display: flex;
  gap: 8px;
  align-items: flex-end;
}

.workspace-chat__input-row :deep(.el-textarea__inner) {
  min-height: 52px !important;
  font-size: 13px;
}
</style>
