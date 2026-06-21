import { describe, it, expect, vi, beforeEach } from 'vitest'
import { updatePromptTemplate, listPromptTemplates } from '../prompt'

vi.mock('../request', () => ({
  default: {
    get: vi.fn(),
    put: vi.fn()
  }
}))

import api from '../request'

describe('prompt API', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('listPromptTemplates 应请求 /prompts', async () => {
    vi.mocked(api.get).mockResolvedValue({ templates: [] })
    await listPromptTemplates()
    expect(api.get).toHaveBeenCalledWith('/prompts')
  })

  it('updatePromptTemplate 应 PUT 正文', async () => {
    vi.mocked(api.put).mockResolvedValue({ promptKey: 'prompt_lineage_chat', content: 'x' })
    await updatePromptTemplate('prompt_lineage_chat', { content: 'hello' })
    expect(api.put).toHaveBeenCalledWith('/prompts/prompt_lineage_chat', { content: 'hello' })
  })
})
