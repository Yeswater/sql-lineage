<template>
  <div class="chat-widget" :class="{ expanded: isExpanded }">
    <!-- 悬浮按钮 -->
    <div v-if="!isExpanded" class="chat-fab" @click="isExpanded = true">
      <el-icon :size="22"><ChatDotRound /></el-icon>
      <span class="fab-label">AI</span>
    </div>

    <!-- 展开后的聊天窗口 -->
    <div v-else class="chat-window">
      <!-- 窗口头部 -->
      <div class="chat-header">
        <div class="chat-header-title">
          <el-icon :size="18"><ChatDotRound /></el-icon>
          <span>AI 智能助手</span>
        </div>
        <div class="chat-header-actions">
          <el-tooltip content="清除对话" placement="bottom">
            <el-button size="small" circle :icon="Delete" @click="clearMessages" />
          </el-tooltip>
          <el-tooltip content="缩小" placement="bottom">
            <el-button size="small" circle :icon="Minus" @click="isExpanded = false" />
          </el-tooltip>
        </div>
      </div>

      <!-- 对话内容区 -->
      <div class="chat-messages" ref="messagesRef">
        <div v-if="!messages.length" class="chat-welcome">
          <el-icon :size="40" color="#409eff"><ChatDotRound /></el-icon>
          <h4>SQL 血缘分析助手</h4>
          <p class="welcome-tips">您可以问我以下问题：</p>
          <div class="welcome-suggestions">
            <div
              v-for="(suggestion, idx) in suggestions"
              :key="idx"
              class="suggestion-item"
              @click="sendMessage(suggestion.text)"
            >
              <el-icon :size="14" style="margin-right: 4px"><QuestionFilled /></el-icon>
              {{ suggestion.label }}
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
            <el-icon v-if="msg.role === 'assistant'" :size="16" color="#409eff"><ChatDotRound /></el-icon>
            <el-icon v-else :size="16" color="#fff"><User /></el-icon>
          </div>
          <div class="message-content">
            <div class="message-bubble" v-html="renderedContent(msg.content)" />
          </div>
        </div>

        <!-- 正在输入状态 -->
        <div v-if="isThinking" class="message assistant">
          <div class="message-avatar">
            <el-icon :size="16" color="#409eff"><ChatDotRound /></el-icon>
          </div>
          <div class="message-content">
            <div class="message-bubble thinking">
              <span class="dot-pulse" />
            </div>
          </div>
        </div>
      </div>

      <!-- 输入区 -->
      <div class="chat-input-area">
        <!-- 上下文选择 -->
        <div v-if="currentAnalysisId" class="chat-context">
          <el-tag size="small" type="info" closable @close="currentAnalysisId = null">
            分析 #{{ currentAnalysisId }} 上下文
          </el-tag>
        </div>
        <div class="chat-input-row">
          <el-input
            v-model="inputMessage"
            type="textarea"
            :rows="1"
            placeholder="输入您的问题..."
            :disabled="isThinking"
            @keydown.enter.exact.prevent="sendMessage(inputMessage)"
            resize="none"
          />
          <el-button
            type="primary"
            :icon="Promotion"
            :loading="isThinking"
            :disabled="!inputMessage.trim()"
            @click="sendMessage(inputMessage)"
            circle
          />
        </div>
        <div class="chat-footer">
          <span class="chat-footer-hint">Enter 发送</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick, onBeforeUnmount } from 'vue'
import { ChatDotRound, Delete, Minus, QuestionFilled, User, Promotion } from '@element-plus/icons-vue'
import { sendChatMessage } from '../api/ai'
import { ElMessage } from 'element-plus'

const props = defineProps({
  /** 当前查看的分析记录 ID，用于提供对话上下文 */
  analysisId: { type: [Number, String], default: null }
})

const emit = defineEmits(['context-required'])

// 状态
const isExpanded = ref(false)
const isThinking = ref(false)
const messages = ref([])
const inputMessage = ref('')
const currentAnalysisId = ref(props.analysisId)
const messagesRef = ref(null)

// AI 对话功能建议列表
const suggestions = [
  { label: '解释当前 SQL 含义', text: '请解释这段 SQL 语句做了什么，涉及哪些表？' },
  { label: '分析数据流向', text: '请分析数据从哪些源表流向哪些目标表？' },
  { label: '字段级血缘关系', text: '请详细说明各字段之间的映射关系' },
  { label: '影响分析', text: '如果修改源表的结构，会影响到哪些下游？' },
  { label: 'SQL 优化建议', text: '请给这段 SQL 提出优化建议（索引、写法等）' },
  { label: '数据建模建议', text: '基于表结构关系，给出数据建模方面的建议' }
]

// 监听 analysisId prop 变化
import { watch } from 'vue'
watch(() => props.analysisId, (val) => {
  if (val) currentAnalysisId.value = val
})

/**
 * 发送消息
 */
async function sendMessage(text) {
  const content = (text || inputMessage.value).trim()
  if (!content) return

  // 添加用户消息
  messages.value.push({ role: 'user', content })
  inputMessage.value = ''

  // 滚动到底部
  scrollToBottom()

  // 正在思考
  isThinking.value = true

  try {
    // 构建历史消息
    const history = JSON.stringify(
      messages.value.slice(0, -1).map(m => ({
        role: m.role,
        content: m.content
      }))
    )

    const res = await sendChatMessage(
      currentAnalysisId.value,
      content,
      history
    )

    // 添加 AI 回复
    const reply = res.data?.reply || '抱歉，我暂时无法回答这个问题。'
    messages.value.push({ role: 'assistant', content: reply })
  } catch (e) {
    ElMessage.error('AI 回复失败: ' + (e.message || '请求错误'))
    messages.value.push({
      role: 'assistant',
      content: '抱歉，AI 服务暂时不可用，请稍后重试。'
    })
  } finally {
    isThinking.value = false
    scrollToBottom()
  }
}

/**
 * 清除对话
 */
function clearMessages() {
  messages.value = []
}

/**
 * 简单的 Markdown 渲染（支持换行、代码块、加粗等）
 */
function renderedContent(content) {
  if (!content) return ''
  let html = content
    // 转义 HTML
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    // 代码块
    .replace(/```(\w*)\n?([\s\S]*?)```/g, '<pre><code>$2</code></pre>')
    // 行内代码
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    // 加粗
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    // 换行
    .replace(/\n/g, '<br>')

  return html
}

/**
 * 滚动到底部
 */
function scrollToBottom() {
  nextTick(() => {
    if (messagesRef.value) {
      messagesRef.value.scrollTop = messagesRef.value.scrollHeight
    }
  })
}

// 清理
onBeforeUnmount(() => {
  // cleanup if needed
})
</script>

<style scoped>
.chat-widget {
  position: fixed;
  bottom: 24px;
  right: 24px;
  z-index: 9999;
  font-family: 'Helvetica Neue', Arial, sans-serif;
}

/* ---------- 悬浮按钮 ---------- */
.chat-fab {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  background: linear-gradient(135deg, #409eff, #337ecc);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 4px 16px rgba(64, 158, 255, 0.4);
  transition: all 0.3s ease;
  user-select: none;
}

.chat-fab:hover {
  transform: scale(1.1);
  box-shadow: 0 6px 24px rgba(64, 158, 255, 0.6);
}

.fab-label {
  font-size: 9px;
  font-weight: 700;
  letter-spacing: 1px;
  margin-top: 1px;
}

/* ---------- 聊天窗口 ---------- */
.chat-window {
  width: 380px;
  height: 560px;
  background: var(--el-bg-color, #fff);
  border-radius: 12px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.15);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  animation: slideUp 0.3s ease;
}

@keyframes slideUp {
  from { opacity: 0; transform: translateY(20px); }
  to { opacity: 1; transform: translateY(0); }
}

/* ---------- 头部 ---------- */
.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  background: linear-gradient(135deg, #409eff, #337ecc);
  color: #fff;
  flex-shrink: 0;
}

.chat-header-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  font-size: 15px;
}

.chat-header-actions {
  display: flex;
  gap: 4px;
}

.chat-header-actions :deep(.el-button) {
  color: #fff;
  border-color: rgba(255, 255, 255, 0.3);
}

.chat-header-actions :deep(.el-button:hover) {
  background: rgba(255, 255, 255, 0.15);
}

/* ---------- 消息列表 ---------- */
.chat-messages {
  flex: 1;
  overflow-y: auto;
  padding: 12px;
  background: var(--el-fill-color-light, #f5f7fa);
}

.chat-welcome {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 24px 16px;
  text-align: center;
}

.chat-welcome h4 {
  margin: 12px 0 8px;
  color: var(--el-text-color-primary, #303133);
}

.welcome-tips {
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
  margin-bottom: 12px;
}

.welcome-suggestions {
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 100%;
}

.suggestion-item {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color, #e4e7ed);
  border-radius: 8px;
  padding: 8px 12px;
  font-size: 12px;
  color: #409eff;
  cursor: pointer;
  transition: all 0.2s;
  display: flex;
  align-items: center;
}

.suggestion-item:hover {
  border-color: #409eff;
  background: #ecf5ff;
}

/* ---------- 消息气泡 ---------- */
.message {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.message.assistant {
  flex-direction: row;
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
  background: #ecf5ff;
}

.message.user .message-avatar {
  background: #409eff;
}

.message-bubble {
  max-width: 260px;
  padding: 8px 12px;
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
}

.message.assistant .message-bubble {
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color, #e4e7ed);
  color: var(--el-text-color-primary, #303133);
}

.message.user .message-bubble {
  background: #409eff;
  color: #fff;
}

.message-bubble :deep(pre) {
  background: var(--el-fill-color, #f5f5f5);
  padding: 8px;
  border-radius: 4px;
  font-size: 11px;
  overflow-x: auto;
  margin: 4px 0;
}

.message-bubble :deep(code) {
  background: var(--el-fill-color, #f5f5f5);
  padding: 1px 4px;
  border-radius: 3px;
  font-size: 11px;
  color: #e65100;
}

.message-bubble.thinking {
  padding: 12px;
  display: flex;
  align-items: center;
}

/* dot pulse animation */
.dot-pulse {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #409eff;
  animation: pulse 1.2s ease-in-out infinite;
}

@keyframes pulse {
  0%, 100% { opacity: 0.3; transform: scale(0.8); }
  50% { opacity: 1; transform: scale(1.2); }
}

/* ---------- 输入区 ---------- */
.chat-input-area {
  border-top: 1px solid var(--el-border-color, #e4e7ed);
  padding: 8px 12px;
  background: var(--el-bg-color, #fff);
  flex-shrink: 0;
}

.chat-context {
  margin-bottom: 6px;
}

.chat-input-row {
  display: flex;
  gap: 8px;
  align-items: flex-end;
}

.chat-input-row :deep(.el-textarea__inner) {
  border-radius: 8px;
  min-height: 36px !important;
  font-size: 13px;
  resize: none;
}

.chat-footer {
  display: flex;
  justify-content: flex-end;
  margin-top: 4px;
}

.chat-footer-hint {
  font-size: 11px;
  color: #c0c4cc;
}
</style>
