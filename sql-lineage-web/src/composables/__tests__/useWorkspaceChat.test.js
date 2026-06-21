import { describe, it, expect, vi, beforeEach } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useWorkspaceChat } from '../useWorkspaceChat'

beforeEach(() => {
  setActivePinia(createPinia())
  vi.clearAllMocks()
})

vi.mock('../../api/ai', () => ({
  listActiveAiModels: vi.fn().mockResolvedValue([{ id: 1, modelName: 'DeepSeek' }]),
  listChatSessions: vi.fn().mockResolvedValue([{ id: 10, title: '测试会话' }]),
  listChatMessages: vi.fn().mockResolvedValue([
    { role: 'user', content: 'hello' },
    { role: 'assistant', content: 'hi' }
  ]),
  createChatSession: vi.fn().mockResolvedValue({ id: 11, title: '新对话' }),
  deleteChatSession: vi.fn().mockResolvedValue(undefined),
  sendChatMessage: vi.fn().mockResolvedValue({ reply: 'AI 回复', toolCalls: [] })
}))

vi.mock('../../api/chatStream', () => ({
  streamChatMessage: vi.fn((_a, _b, _c, _d, _e, handlers) => {
    handlers.onChunk('流式')
    handlers.onDone({ reply: '流式AI 回复', toolCalls: [] })
    return Promise.resolve()
  })
}))

vi.mock('../../api/lineage', () => ({
  batchAnalyze: vi.fn().mockResolvedValue({ taskId: 'task-001' })
}))

import {
  listActiveAiModels,
  listChatSessions,
  listChatMessages,
  createChatSession,
  sendChatMessage,
  deleteChatSession
} from '../../api/ai'
import { streamChatMessage } from '../../api/chatStream'

describe('useWorkspaceChat', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('init 应加载模型并选中首个会话', async () => {
    const chat = useWorkspaceChat()
    await chat.init()

    expect(listActiveAiModels).toHaveBeenCalled()
    expect(listChatSessions).toHaveBeenCalled()
    expect(chat.activeSessionId.value).toBe(10)
    expect(chat.messages.value).toHaveLength(2)
    expect(listChatMessages).toHaveBeenCalledWith(10)
  })

  it('createSession 应创建并选中空会话', async () => {
    const chat = useWorkspaceChat()
    await chat.createSession('自定义标题')

    expect(createChatSession).toHaveBeenCalledWith(
      expect.objectContaining({ title: '自定义标题' })
    )
    expect(chat.activeSessionId.value).toBe(11)
    expect(chat.messages.value).toHaveLength(0)
  })

  it('sendMessage 无会话时应自动创建并追加回复', async () => {
    const chat = useWorkspaceChat()
    chat.sessions.value = []
    chat.activeSessionId.value = null

    await chat.sendMessage('分析 orders 表')

    expect(createChatSession).toHaveBeenCalled()
    expect(streamChatMessage).toHaveBeenCalled()
    expect(chat.messages.value.some(m => m.role === 'assistant' && m.content === '流式AI 回复')).toBe(true)
  })

  it('removeSession 应删除并切换会话', async () => {
    const chat = useWorkspaceChat()
    chat.sessions.value = [
      { id: 10, title: 'A' },
      { id: 20, title: 'B' }
    ]
    chat.activeSessionId.value = 10

    await chat.removeSession(10)

    expect(deleteChatSession).toHaveBeenCalledWith(10)
    expect(chat.sessions.value).toHaveLength(1)
    expect(chat.activeSessionId.value).toBe(20)
  })

  it('stopGeneration 应中断流式生成并标记已中断', async () => {
    streamChatMessage.mockImplementationOnce((_a, _b, _c, _d, _e, handlers, _scene, signal) => {
      handlers.onChunk('部分')
      return new Promise((_resolve, reject) => {
        signal?.addEventListener('abort', () => {
          reject(new DOMException('Aborted', 'AbortError'))
        })
      })
    })

    const chat = useWorkspaceChat()
    const sendPromise = chat.sendMessage('测试中断')

    await vi.waitFor(() => expect(streamChatMessage).toHaveBeenCalled())
    expect(chat.isThinking.value).toBe(true)

    chat.stopGeneration()
    await sendPromise

    expect(streamChatMessage.mock.calls[0][7]?.aborted).toBe(true)
    expect(chat.isThinking.value).toBe(false)
    const assistant = chat.messages.value.find(m => m.role === 'assistant')
    expect(assistant?.content).toContain('（已中断）')
  })

  it('submitSqlAnalysis 应创建任务消息', async () => {
    const chat = useWorkspaceChat()
    await chat.submitSqlAnalysis('SELECT 1')

    expect(chat.messages.value.some(m => m.taskId === 'task-001')).toBe(true)
  })
})
