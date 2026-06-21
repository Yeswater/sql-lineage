import { describe, it, expect } from 'vitest'
import {
  AiPlatformTab,
  AI_PLATFORM_TAB_DEFAULT,
  parseAiPlatformTab,
  buildAiPlatformTabQuery
} from '../enums/aiPlatformTab'

describe('aiPlatformTab', () => {
  it('parseAiPlatformTab 非法值回退默认', () => {
    expect(parseAiPlatformTab(undefined)).toBe(AI_PLATFORM_TAB_DEFAULT)
    expect(parseAiPlatformTab('invalid')).toBe(AI_PLATFORM_TAB_DEFAULT)
  })

  it('parseAiPlatformTab 合法 Tab', () => {
    expect(parseAiPlatformTab(AiPlatformTab.MCP)).toBe(AiPlatformTab.MCP)
    expect(parseAiPlatformTab('models')).toBe(AiPlatformTab.MODELS)
  })

  it('buildAiPlatformTabQuery 输出 tab 字段', () => {
    expect(buildAiPlatformTabQuery(AiPlatformTab.PROMPTS)).toEqual({ tab: 'prompts' })
  })
})
