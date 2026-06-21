import { ref, nextTick, type Ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  sendChatMessage,
  listActiveAiModels,
  createChatSession,
  listChatSessions,
  listChatMessages,
  deleteChatSession,
  type ChatSession,
  type AiModel,
  type ChatToolCall
} from '../api/ai'
import { streamChatMessage } from '../api/chatStream'
import { batchAnalyze } from '../api/lineage'
import {
  WorkspaceSceneMode,
  type WorkspaceSceneMode as SceneMode
} from '../shared/enums/workspaceSceneMode'
import { useWorkspaceContextStore } from '../stores/workspaceContext'

/** 工作区聊天消息 */
export interface WorkspaceChatMessage {
  /** 角色：user / assistant */
  role: 'user' | 'assistant'
  /** 消息正文 */
  content: string
  /** Tool 调用卡片（assistant 消息） */
  toolCalls?: ChatToolCall[]
  /** 异步分析任务 ID（assistant 消息卡片） */
  taskId?: string
}

/** 工作区对话建议项 */
export interface ChatSuggestion {
  label: string
  text: string
}

/** 默认对话建议 */
export const WORKSPACE_CHAT_SUGGESTIONS: ChatSuggestion[] = [
  { label: '解释 SQL 含义', text: '请解释这段 SQL 语句做了什么，涉及哪些表？' },
  { label: '分析数据流向', text: '请分析数据从哪些源表流向哪些目标表？' },
  { label: '字段级血缘', text: '请详细说明各字段之间的映射关系' },
  { label: '影响分析', text: '如果修改源表的结构，会影响到哪些下游？' },
  { label: 'SQL 优化建议', text: '请给这段 SQL 提出优化建议（索引、写法等）' }
]

/**
 * AI 工作区会话与对话 composable（US904）
 */
export function useWorkspaceChat(messagesContainerRef?: Ref<HTMLElement | null>) {
  const workspaceContext = useWorkspaceContextStore()
  const sessions = ref<ChatSession[]>([])
  const activeSessionId = ref<number | null>(null)
  const messages = ref<WorkspaceChatMessage[]>([])
  const activeModels = ref<AiModel[]>([])
  const selectedModelId = ref<number | null>(null)
  const analysisId = ref<number | string | null>(null)
  const sceneMode = ref<SceneMode>(WorkspaceSceneMode.CHAT)
  const isThinking = ref(false)
  const sessionsLoading = ref(false)
  const messagesLoading = ref(false)
  let streamAbortController: AbortController | null = null

  /** 是否为用户主动中断 */
  function isAbortError(err: unknown): boolean {
    if (!err || typeof err !== 'object') {
      return false
    }
    const name = (err as Error).name
    return name === 'AbortError' || streamAbortController?.signal.aborted === true
  }

  /** 标记助手消息为已中断 */
  function markAssistantInterrupted(assistantIdx: number) {
    const current = messages.value[assistantIdx]?.content?.trim()
    messages.value[assistantIdx].content = current
      ? `${messages.value[assistantIdx].content}\n\n（已中断）`
      : '（已中断）'
  }

  /** 滚动消息区到底部 */
  function scrollToBottom() {
    nextTick(() => {
      const el = messagesContainerRef?.value
      if (el) {
        el.scrollTop = el.scrollHeight
      }
    })
  }

  /** 加载可用模型 */
  async function loadModels() {
    try {
      activeModels.value = await listActiveAiModels()
      if (activeModels.value.length && selectedModelId.value == null) {
        selectedModelId.value = activeModels.value[0].id ?? null
      }
    } catch {
      activeModels.value = []
    }
  }

  /** 加载会话列表 */
  async function loadSessions() {
    sessionsLoading.value = true
    try {
      sessions.value = await listChatSessions()
    } catch {
      sessions.value = []
    } finally {
      sessionsLoading.value = false
    }
  }

  /** 加载指定会话消息 */
  async function loadMessages(sessionId: number) {
    messagesLoading.value = true
    try {
      const rows = await listChatMessages(sessionId)
      messages.value = (rows || []).map(m => ({
        role: m.role as 'user' | 'assistant',
        content: m.content,
        toolCalls: m.toolCalls?.length ? m.toolCalls : undefined,
        taskId: m.taskId || undefined
      }))
    } catch {
      messages.value = []
      ElMessage.error('加载会话消息失败')
    } finally {
      messagesLoading.value = false
      scrollToBottom()
    }
  }

  /** 选择会话 */
  async function selectSession(sessionId: number) {
    if (activeSessionId.value === sessionId) {
      return
    }
    activeSessionId.value = sessionId
    const session = sessions.value.find(s => s.id === sessionId)
    if (session?.analysisId != null) {
      analysisId.value = session.analysisId
    }
    if (session?.modelId != null) {
      selectedModelId.value = session.modelId
    }
    await loadMessages(sessionId)
  }

  /** 新建会话 */
  async function createSession(title?: string, preserveMessages = false) {
    try {
      const session = await createChatSession({
        title: title || '新对话',
        analysisId: analysisId.value != null ? Number(analysisId.value) : undefined,
        modelId: selectedModelId.value ?? undefined
      })
      sessions.value.unshift(session)
      activeSessionId.value = session.id
      if (!preserveMessages) {
        messages.value = []
      }
      return session
    } catch (e) {
      ElMessage.error('创建会话失败')
      throw e
    }
  }

  /** 删除会话 */
  async function removeSession(sessionId: number) {
    try {
      await deleteChatSession(sessionId)
      sessions.value = sessions.value.filter(s => s.id !== sessionId)
      if (activeSessionId.value === sessionId) {
        if (sessions.value.length) {
          await selectSession(sessions.value[0].id)
        } else {
          activeSessionId.value = null
          messages.value = []
        }
      }
      ElMessage.success('已删除会话')
    } catch {
      ElMessage.error('删除会话失败')
    }
  }

  /** 确保存在当前会话（首条消息时自动创建） */
  async function ensureSession(firstMessage: string) {
    if (activeSessionId.value != null) {
      return activeSessionId.value
    }
    const title = firstMessage.length > 24 ? `${firstMessage.slice(0, 24)}…` : firstMessage
    const session = await createSession(title, true)
    return session.id
  }

  /** 中断当前 AI 生成 */
  function stopGeneration() {
    if (streamAbortController) {
      streamAbortController.abort()
      streamAbortController = null
    }
    isThinking.value = false
  }

  /** 发送消息（优先 SSE 流式，失败降级同步） */
  async function sendMessage(text: string) {
    const content = text.trim()
    if (!content || isThinking.value) {
      return
    }

    messages.value.push({ role: 'user', content })
    scrollToBottom()
    isThinking.value = true

    const assistantIdx = messages.value.length
    messages.value.push({ role: 'assistant', content: '', toolCalls: [] })

    streamAbortController = new AbortController()
    const signal = streamAbortController.signal

    try {
      const sessionId = await ensureSession(content)
      if (signal.aborted) {
        markAssistantInterrupted(assistantIdx)
        return
      }

      const history = JSON.stringify(
        messages.value.slice(0, assistantIdx).map(m => ({ role: m.role, content: m.content }))
      )

      let streamFailedEarly = true
      try {
        await streamChatMessage(
          analysisId.value,
          content,
          history,
          sessionId,
          selectedModelId.value,
          {
            onChunk: chunk => {
              if (signal.aborted) {
                return
              }
              streamFailedEarly = false
              messages.value[assistantIdx].content += chunk
              scrollToBottom()
            },
            onDone: reply => {
              if (signal.aborted) {
                return
              }
              if (reply.reply) {
                messages.value[assistantIdx].content = reply.reply
              }
              messages.value[assistantIdx].toolCalls = reply.toolCalls || []
            },
            onError: msg => {
              throw new Error(msg)
            }
          },
          sceneMode.value,
          signal
        )
      } catch (streamErr) {
        if (isAbortError(streamErr) || signal.aborted) {
          markAssistantInterrupted(assistantIdx)
          return
        }
        if (!streamFailedEarly && messages.value[assistantIdx].content.length > 0) {
          throw streamErr
        }
        const res = await sendChatMessage(
          analysisId.value,
          content,
          history,
          sessionId,
          selectedModelId.value,
          sceneMode.value
        )
        if (signal.aborted) {
          markAssistantInterrupted(assistantIdx)
          return
        }
        messages.value[assistantIdx].content = res?.reply || '抱歉，我暂时无法回答这个问题。'
        messages.value[assistantIdx].toolCalls = res?.toolCalls || []
      }

      if (signal.aborted) {
        markAssistantInterrupted(assistantIdx)
        return
      }

      await loadSessions()
    } catch (e) {
      if (isAbortError(e)) {
        markAssistantInterrupted(assistantIdx)
        return
      }
      const err = e as Error
      ElMessage.error(`AI 回复失败: ${err.message || '请求错误'}`)
      messages.value[assistantIdx].content = '抱歉，AI 服务暂时不可用，请稍后重试。'
    } finally {
      streamAbortController = null
      isThinking.value = false
      scrollToBottom()
    }
  }

  /** 绑定分析上下文（#analysisId） */
  function bindAnalysis(id: number | null) {
    analysisId.value = id
    workspaceContext.pinAnalysis(id)
  }

  /** 提交 SQL 异步分析任务 */
  async function submitSqlAnalysis(sqlText: string) {
    const content = sqlText.trim()
    if (!content || isThinking.value) {
      return
    }

    messages.value.push({ role: 'user', content: `\`\`\`sql\n${content}\n\`\`\`` })
    scrollToBottom()
    isThinking.value = true

    const assistantIdx = messages.value.length
    messages.value.push({ role: 'assistant', content: '正在提交血缘分析任务…' })

    try {
      await ensureSession('SQL 分析')
      const res = await batchAnalyze([content], '工作区分析')
      const taskId = res?.taskId as string | undefined
      messages.value[assistantIdx] = {
        role: 'assistant',
        content: taskId ? '分析任务已创建，可在右栏跟踪进度。' : '分析任务已提交。',
        taskId
      }
      if (taskId) {
        workspaceContext.pinTask(taskId)
      }
      await loadSessions()
    } catch (e) {
      const err = e as Error
      ElMessage.error(`提交分析失败: ${err.message || '请求错误'}`)
      messages.value[assistantIdx].content = '提交分析失败，请稍后重试。'
    } finally {
      isThinking.value = false
      scrollToBottom()
    }
  }

  /** 清空当前会话消息（仅前端，不删服务端） */
  function clearMessages() {
    messages.value = []
  }

  /** 初始化：模型 + 会话 + 默认选中 */
  async function init() {
    await Promise.all([loadModels(), loadSessions()])
    if (sessions.value.length) {
      await selectSession(sessions.value[0].id)
    }
  }

  return {
    sessions,
    activeSessionId,
    messages,
    activeModels,
    selectedModelId,
    analysisId,
    isThinking,
    sessionsLoading,
    messagesLoading,
    sceneMode,
    init,
    loadSessions,
    selectSession,
    createSession,
    removeSession,
    sendMessage,
    stopGeneration,
    submitSqlAnalysis,
    bindAnalysis,
    clearMessages,
    scrollToBottom
  }
}
