/** Chat Tool 调用记录 */
export interface ChatToolCall {
  toolName: string
  toolLabel: string
  parametersSummary: string
  resultSummary: string
  linkPath?: string
}

/** AI 对话回复 */
export interface ChatReply {
  reply: string
  toolCalls?: ChatToolCall[]
}

/** SSE 流式完成回调 */
export interface ChatStreamHandlers {
  onChunk: (chunk: string) => void
  onDone: (reply: ChatReply) => void
  onError: (message: string) => void
}

/**
 * SSE 流式发送 Chat 消息
 */
export async function streamChatMessage(
  analysisId: number | string | null,
  message: string,
  history: string,
  sessionId: number | null | undefined,
  modelId: number | null | undefined,
  handlers: ChatStreamHandlers,
  sceneMode?: string | null,
  signal?: AbortSignal
): Promise<void> {
  const token = localStorage.getItem('token')
  const response = await fetch('/api/v1/ai/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({ analysisId, message, history, sessionId, modelId, sceneMode }),
    signal
  })

  if (!response.ok) {
    handlers.onError(`HTTP ${response.status}`)
    return
  }

  const reader = response.body?.getReader()
  if (!reader) {
    handlers.onError('无法读取流式响应')
    return
  }

  const decoder = new TextDecoder()
  let buffer = ''
  let currentEvent = 'message'

  const processBlock = (block: string) => {
    const lines = block.split('\n')
    let eventName = currentEvent
    const dataLines: string[] = []
    for (const line of lines) {
      if (line.startsWith('event:')) {
        eventName = line.slice(6).trim()
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trimStart())
      }
    }
    const data = dataLines.join('\n')
    if (!data) {
      return
    }
    if (eventName === 'done') {
      try {
        const parsed = JSON.parse(data) as ChatReply
        handlers.onDone(parsed)
      } catch {
        handlers.onDone({ reply: data, toolCalls: [] })
      }
    } else if (eventName === 'error') {
      handlers.onError(data)
    } else {
      handlers.onChunk(data)
    }
  }

  while (true) {
    let readResult
    try {
      readResult = await reader.read()
    } catch (err) {
      if (signal?.aborted) {
        return
      }
      throw err
    }
    const { done, value } = readResult
    if (done) {
      break
    }
    buffer += decoder.decode(value, { stream: true })
    const parts = buffer.split('\n\n')
    buffer = parts.pop() || ''
    for (const part of parts) {
      if (part.trim()) {
        processBlock(part)
      }
    }
  }
  if (buffer.trim()) {
    processBlock(buffer)
  }
}
