import { describe, it, expect, vi, beforeEach } from 'vitest'

vi.mock('../request', () => ({
  default: {
    get: vi.fn()
  }
}))

describe('search API', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('search 返回正确格式', async () => {
    const mockData = { tables: [{ id: '1', name: 'orders' }], analyses: [], total: 1 }
    const request = await import('../request')
    request.default.get.mockResolvedValue(mockData)

    const { search } = await import('../search')
    const result = await search({ q: 'orders' })

    expect(result).toHaveProperty('tables')
    expect(result).toHaveProperty('analyses')
    expect(result).toHaveProperty('total')
    expect(request.default.get).toHaveBeenCalledWith('/search', { params: { q: 'orders' } })
  })
})
