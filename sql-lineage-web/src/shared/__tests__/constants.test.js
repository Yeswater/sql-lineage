import { describe, it, expect } from 'vitest'
import { CONFIDENCE_COLORS, DIRECTION_OPTIONS } from '../constants'

describe('置信度颜色映射', () => {
  it('F-006: 应包含所有 5 个置信度级别', () => {
    expect(Object.keys(CONFIDENCE_COLORS)).toHaveLength(5)
    expect(CONFIDENCE_COLORS).toHaveProperty('HYBRID')
    expect(CONFIDENCE_COLORS).toHaveProperty('EXACT')
    expect(CONFIDENCE_COLORS).toHaveProperty('HEURISTIC')
    expect(CONFIDENCE_COLORS).toHaveProperty('FUZZY')
    expect(CONFIDENCE_COLORS).toHaveProperty('UNKNOWN')
  })

  it('F-007: HYBRID 应为深紫色', () => {
    expect(CONFIDENCE_COLORS.HYBRID).toBe('#673ab7')
  })

  it('F-008: UNKNOWN 应为蓝灰色', () => {
    expect(CONFIDENCE_COLORS.UNKNOWN).toBe('#78909c')
  })
})

describe('方向选项', () => {
  it('应包含 3 个方向选项', () => {
    expect(DIRECTION_OPTIONS).toHaveLength(3)
    expect(DIRECTION_OPTIONS[0].value).toBe('both')
    expect(DIRECTION_OPTIONS[1].value).toBe('upstream')
    expect(DIRECTION_OPTIONS[2].value).toBe('downstream')
  })
})
