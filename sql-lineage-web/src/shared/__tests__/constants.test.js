import { describe, it, expect } from 'vitest'
import { CONFIDENCE_COLORS, CONFIDENCE_LABELS, CONFIDENCE_TAG_TYPES, DIRECTION_OPTIONS } from '../constants'

describe('置信度颜色映射', () => {
  it('F-006: 应包含后端 ConfidenceLevel 七档', () => {
    expect(Object.keys(CONFIDENCE_COLORS)).toHaveLength(7)
    expect(CONFIDENCE_COLORS).toHaveProperty('HYBRID')
    expect(CONFIDENCE_COLORS).toHaveProperty('PARSER_HIGH')
    expect(CONFIDENCE_COLORS).toHaveProperty('PARSER_MEDIUM')
    expect(CONFIDENCE_COLORS).toHaveProperty('AI_HIGH')
    expect(CONFIDENCE_COLORS).toHaveProperty('AI_MEDIUM')
    expect(CONFIDENCE_COLORS).toHaveProperty('AI_LOW')
    expect(CONFIDENCE_COLORS).toHaveProperty('CONFLICT')
  })

  it('F-007: HYBRID 应为深紫色', () => {
    expect(CONFIDENCE_COLORS.HYBRID).toBe('#673ab7')
  })

  it('F-008: CONFLICT 应为红色', () => {
    expect(CONFIDENCE_COLORS.CONFLICT).toBe('#e53935')
  })

  it('标签类型应与七档枚举对齐', () => {
    expect(Object.keys(CONFIDENCE_TAG_TYPES)).toHaveLength(7)
    expect(CONFIDENCE_TAG_TYPES.CONFLICT).toBe('danger')
  })

  it('中文标签应覆盖七档枚举', () => {
    expect(Object.keys(CONFIDENCE_LABELS)).toHaveLength(7)
    expect(CONFIDENCE_LABELS.HYBRID).toBe('混合·一致')
    expect(CONFIDENCE_LABELS.CONFLICT).toBe('冲突·待审')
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
