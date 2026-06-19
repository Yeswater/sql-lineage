import { setupServer } from 'msw/node'
import { HttpResponse, http } from 'msw'

export const handlers = [
  http.get('/api/v1/sqllineage/browse', ({ request }) => {
    const url = new URL(request.url)
    const tableName = url.searchParams.get('tableName')
    if (tableName === 'not_exist') {
      return HttpResponse.json({
        code: 200,
        data: {
          upstream: [],
          downstream: [],
          upstreamSummary: '未找到血缘关系',
          downstreamSummary: '未找到血缘关系'
        }
      })
    }
    return HttpResponse.json({
      code: 200,
      data: {
        upstream: [{ id: 1, name: 'table_a' }],
        downstream: [{ id: 2, name: 'table_b' }],
        upstreamSummary: '涉及 1 层、1 张上游表',
        downstreamSummary: '涉及 1 层、1 张下游表'
      }
    })
  }),
  http.post('/api/v1/ai/chat', () => {
    return HttpResponse.json({
      code: 200,
      data: { reply: '分析结果...', sessionId: 'abc-123' }
    })
  })
]

export const server = setupServer(...handlers)
