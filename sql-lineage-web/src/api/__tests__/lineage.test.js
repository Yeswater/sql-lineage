import { describe, it, expect, beforeAll, afterAll, afterEach } from 'vitest'
import { HttpResponse, http } from 'msw'
import { server } from './server'
import { sendChatMessage } from '../ai'
import { analyzeLineage } from '../lineage'

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }))
afterEach(() => server.resetHandlers())
afterAll(() => server.close())

describe('analyzeLineage', () => {
  it('F-001: 应构造正确的 URL 和参数', async () => {
    const result = await analyzeLineage('ods.orders', 'both', 10)
    expect(result).toBeDefined()
    expect(result.upstream).toBeInstanceOf(Array)
    expect(result.downstream).toBeInstanceOf(Array)
  })

  it('F-002: 响应拦截器应正确解包 Result 结构', async () => {
    const result = await analyzeLineage('ods.orders', 'both', 5)
    expect(result).not.toHaveProperty('code')
    expect(result).toHaveProperty('upstream')
    expect(result).toHaveProperty('downstream')
  })

  it('F-003: 错误响应应触发 Promise.reject', async () => {
    server.use(
      http.get('/api/v1/sqllineage/browse', () =>
        // 后端 API 统一返回 HTTP 200，仅在 Result.code 中标记错误
        HttpResponse.json({ code: 500, message: '服务内部错误', data: null })
      )
    )
    await expect(analyzeLineage('ods.orders', 'both', 5)).rejects.toThrow('服务内部错误')
  })

  it('F-005: 表不存在时返回空上下游', async () => {
    const result = await analyzeLineage('not_exist', 'both', 5)
    expect(result.upstream).toEqual([])
    expect(result.downstream).toEqual([])
  })
})

describe('sendChatMessage', () => {
  it('F-004: 应使用正确的端点和参数', async () => {
    const result = await sendChatMessage(1, 'hello', [])
    expect(result).toBeDefined()
    expect(result.reply).toBe('分析结果...')
    expect(result.sessionId).toBe('abc-123')
  })
})
