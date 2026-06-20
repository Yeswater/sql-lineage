import { describe, it, expect } from 'vitest'
import { formatTime, formatSize, relationTagType, confidenceColor, confidenceLabel, confidenceLegendItems } from '../utils'

describe('formatTime', () => {
  it('F-009: 应正确格式化正常时间', () => {
    const date = new Date('2026-06-19T10:30:00')
    expect(formatTime(date)).toBe('2026/06/19 10:30:00')
  })

  it('F-010: null/undefined 应返回短横线', () => {
    expect(formatTime(null)).toBe('-')
    expect(formatTime(undefined)).toBe('-')
  })

  it('空字符串应返回短横线', () => {
    expect(formatTime('')).toBe('-')
  })
})

describe('formatSize', () => {
  it('F-011: 应正确处理各单位的边界', () => {
    expect(formatSize(0)).toBe('0 B')
    expect(formatSize(1023)).toBe('1023.00 B')
    expect(formatSize(1024)).toBe('1.00 KB')
    expect(formatSize(1048576)).toBe('1.00 MB')
    expect(formatSize(1073741824)).toBe('1.00 GB')
  })

  it('null/undefined 应返回短横线', () => {
    expect(formatSize(null)).toBe('-')
    expect(formatSize(undefined)).toBe('-')
  })
})

describe('relationTagType', () => {
  it('F-012: 应返回正确的 tag type', () => {
    expect(relationTagType('PARSER_HIGH')).toBe('success')
    expect(relationTagType('HYBRID')).toBe('warning')
    expect(relationTagType('AI_MEDIUM')).toBe('info')
    expect(relationTagType('CONFLICT')).toBe('danger')
    expect(relationTagType('INVALID')).toBe('info')
  })
})

describe('confidenceLabel', () => {
  it('应将枚举名转为中文', () => {
    expect(confidenceLabel('HYBRID')).toBe('交叉验证')
    expect(confidenceLabel('PARSER_HIGH')).toBe('引擎解析（高）')
    expect(confidenceLabel('CONFLICT')).toBe('冲突待审')
  })

  it('空值应返回短横线', () => {
    expect(confidenceLabel(null)).toBe('-')
    expect(confidenceLabel('')).toBe('-')
  })

  it('未知值应原样返回', () => {
    expect(confidenceLabel('UNKNOWN_ENUM')).toBe('UNKNOWN_ENUM')
  })
})

describe('confidenceLegendItems', () => {
  it('应返回 7 项且含中文标签', () => {
    const items = confidenceLegendItems()
    expect(items).toHaveLength(7)
    expect(items[0].label).toBe('交叉验证')
    expect(items[0].color).toBe('#673ab7')
  })
})

describe('confidenceColor', () => {
  it('应返回正确的颜色值', () => {
    expect(confidenceColor('HYBRID')).toBe('#673ab7')
    expect(confidenceColor('PARSER_HIGH')).toBe('#4caf50')
    expect(confidenceColor('PARSER_MEDIUM')).toBe('#8bc34a')
    expect(confidenceColor('AI_MEDIUM')).toBe('#03a9f4')
    expect(confidenceColor('CONFLICT')).toBe('#f44336')
    expect(confidenceColor('INVALID')).toBe('#78909c')
  })
})
