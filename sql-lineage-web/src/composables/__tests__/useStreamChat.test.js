import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'

describe('useStreamChat', () => {
  beforeEach(() => {
    vi.stubGlobal('fetch', vi.fn())
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('sendMessage 添加用户消息', async () => {
    const { useStreamChat } = await import('../useStreamChat')
    const { messages, sendMessage } = useStreamChat('123')

    vi.mocked(fetch).mockResolvedValue({
      ok: true,
      body: {
        getReader: () => {
          let called = false
          return {
            read: () => {
              if (!called) { called = true; return { done: false, value: new TextEncoder().encode('Hello') } }
              return { done: true, value: undefined }
            }
          }
        }
      }
    })

    await sendMessage('test message')
    expect(messages.value.length).toBe(2)
    expect(messages.value[0].role).toBe('user')
    expect(messages.value[0].content).toBe('test message')
    expect(messages.value[1].role).toBe('assistant')
  })

  it('clearMessages 清空对话', async () => {
    const { useStreamChat } = await import('../useStreamChat')
    const { messages, clearMessages } = useStreamChat('123')
    messages.value.push({ role: 'user', content: 'hello' })
    clearMessages()
    expect(messages.value.length).toBe(0)
  })
})
