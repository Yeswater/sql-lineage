import { describe, it, expect } from 'vitest'
import {
  WorkspaceSceneMode,
  applySlashCommand,
  parseAnalysisMention,
  looksLikeSql
} from '../workspaceSceneMode'

describe('workspaceSceneMode', () => {
  it('applySlashCommand 应解析 /impact', () => {
    const r = applySlashCommand('/impact orders')
    expect(r.mode).toBe(WorkspaceSceneMode.IMPACT)
    expect(r.text).toBe('orders')
  })

  it('parseAnalysisMention 应提取 #123', () => {
    const r = parseAnalysisMention('请解释 #42 的血缘')
    expect(r.analysisId).toBe(42)
    expect(r.text).toContain('请解释')
  })

  it('looksLikeSql 应识别 SELECT', () => {
    expect(looksLikeSql('SELECT 1')).toBe(true)
    expect(looksLikeSql('hello')).toBe(false)
  })
})
