/**
 * Excel 单元格安全写入：避免 WPS/Excel 将内容识别为公式（=HYPERLINK 等）
 */

import type { Cell } from 'exceljs'

/** 公式注入危险首字符 */
const FORMULA_PREFIX = /^[=+\-@\t\r]/

/**
 * 转义可能被识别为公式的字符串
 */
export function sanitizeExcelCellValue(value: unknown): string {
  if (value == null) {
    return ''
  }
  const text = String(value)
  if (FORMULA_PREFIX.test(text)) {
    return `'${text}`
  }
  return text
}

/**
 * 以纯文本格式写入单元格（推荐用于 SQL、表名、用户输入）
 */
export function applySafeExcelCell(cell: Cell, value: unknown): void {
  cell.value = sanitizeExcelCellValue(value)
  cell.numFmt = '@'
}

/**
 * 写入 URL 为纯文本（不使用 hyperlink 公式，WPS 兼容）
 */
export function applyUrlExcelCell(cell: Cell, url: string): void {
  applySafeExcelCell(cell, url)
  if (url) {
    cell.font = { color: { argb: 'FF1565C0' }, underline: true }
  }
}

/**
 * 批量写入行数据（对象 values）
 */
export function sanitizeRowValues(row: Record<string, unknown>): Record<string, unknown> {
  const out: Record<string, unknown> = {}
  for (const [key, val] of Object.entries(row)) {
    out[key] = typeof val === 'string' || typeof val === 'number' ? sanitizeExcelCellValue(val) : val
  }
  return out
}
