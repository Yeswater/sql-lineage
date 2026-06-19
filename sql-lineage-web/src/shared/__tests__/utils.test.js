import { describe, it, expect } from 'vitest'
import { formatTime, formatSize, relationTagType, confidenceColor } from '../utils'

describe('formatTime', () => {
  it('F-009: 应正确格式化正常时间', () => {
    const date = new Date('2026-06-19T10:30:00')
    expect(formatTime(date)).toBe('2026-06-19 10:30:00')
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
    expect(relationTagType('EXACT')).toBe('success')
    expect(relationTagType('HYBRID')).toBe('warning')
    expect(relationTagType('HEURISTIC')).toBe('warning')
    expect(relationTagType('FUZZY')).toBe('info')
    expect(relationTagType('UNKNOWN')).toBe('info')
    expect(relationTagType('INVALID')).toBe('info')
  })
})

describe('confidenceColor', () => {
  it('应返回正确的颜色值', () => {
    expect(confidenceColor('HYBRID')).toBe('#673ab7')
    expect(confidenceColor('EXACT')).toBe('#4caf50')
    expect(confidenceColor('HEURISTIC')).toBe('#ff9800')
    expect(confidenceColor('FUZZY')).toBe('#2196f3')
    expect(confidenceColor('UNKNOWN')).toBe('#78909c')
    expect(confidenceColor('INVALID')).toBe('#78909c')
  })
})
