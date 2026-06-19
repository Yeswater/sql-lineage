import { ref } from 'vue'

/**
 * AI 聊天流式输出 composable
 * 支持 SSE 逐字展示和对话历史管理
 */
export function useStreamChat(analysisId) {
  const messages = ref([])
  const streaming = ref(false)

  /**
   * 发送消息并接收流式响应
   * @param {string} content - 用户消息
   */
  async function sendMessage(content) {
    // 添加用户消息
    messages.value.push({ role: 'user', content, timestamp: Date.now() })

    // 添加占位助手消息
    const assistantIdx = messages.value.length
    messages.value.push({ role: 'assistant', content: '', timestamp: Date.now() })
    streaming.value = true

    try {
      const response = await fetch(`/api/v1/ai/chat/stream?analysisId=${analysisId}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message: content,
          history: messages.value.slice(0, -1).map(m => ({ role: m.role, content: m.content }))
        })
      })

      if (!response.ok) throw new Error(`HTTP ${response.status}`)

      const reader = response.body.getReader()
      const decoder = new TextDecoder()

      while (true) {
        const { done, value } = await reader.read()
        if (done) break
        const text = decoder.decode(value, { stream: true })
        messages.value[assistantIdx].content += text
      }
    } catch (e) {
      messages.value[assistantIdx].content = `请求失败: ${e.message}`
    } finally {
      streaming.value = false
    }
  }

  /**
   * 清除对话历史
   */
  function clearMessages() {
    messages.value = []
  }

  /**
   * 从 localStorage 恢复对话历史
   */
  function loadHistory(key = 'chat_history') {
    try {
      const saved = localStorage.getItem(key)
      if (saved) messages.value = JSON.parse(saved)
    } catch { /* ignore */ }
  }

  /**
   * 持久化对话历史到 localStorage
   */
  function saveHistory(key = 'chat_history') {
    try {
      localStorage.setItem(key, JSON.stringify(messages.value.slice(-50)))
    } catch { /* ignore */ }
  }

  return { messages, streaming, sendMessage, clearMessages, loadHistory, saveHistory }
}
