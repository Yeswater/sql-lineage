import dayjs from 'dayjs'
import {
  CONFIDENCE_COLORS,
  CONFIDENCE_LABELS,
  CONFIDENCE_LINE_WIDTH,
  CONFIDENCE_TAG_TYPES,
  PARSE_SOURCE_LABELS,
  AUDIT_STATUS_LABELS
} from './constants'

/**
 * 共享工具函数
 * <p>
 * 集中管理格式化、映射等通用函数，
 * 避免在各组件中重复实现。
 */

/**
 * 格式化时间
 * @param {string|Date|number|null|undefined} time - 时间值
 * @param {string} format - 格式化模板，默认 YYYY-MM-DD HH:mm:ss
 * @returns {string} 格式化后的时间字符串，空值返回短横线
 */
export function formatTime(time: string | Date | number | null | undefined, format = 'YYYY/MM/DD HH:mm:ss') {
  if (!time) return '-'
  return dayjs(time).format(format)
}

/**
 * 列表用 SQL 摘要截断
 */
export function truncateSql(sql: string | null | undefined, maxLen = 48) {
  if (!sql) return '-'
  const trimmed = sql.replace(/\s+/g, ' ').trim()
  if (trimmed.length <= maxLen) return trimmed
  return trimmed.substring(0, maxLen) + '...'
}

/**
 * Hover 展示用：简单 SQL 格式化（关键字换行）
 */
export function formatSqlPreview(sql: string | null | undefined) {
  if (!sql) return ''
  return sql
    .replace(/\s+/g, ' ')
    .replace(/\b(SELECT|FROM|WHERE|JOIN|LEFT JOIN|RIGHT JOIN|INNER JOIN|GROUP BY|ORDER BY|HAVING|INSERT INTO|UPDATE|DELETE FROM|WITH|UNION ALL|UNION|CREATE TABLE|ALTER TABLE)\b/gi, '\n$1')
    .trim()
}

/**
 * 格式化文件大小（Bytes → 可读字符串）
 * @param {number|null|undefined} bytes - 字节数
 * @returns {string} 可读文件大小字符串
 */
export function formatSize(bytes: number | null | undefined) {
  if (!bytes && bytes !== 0) return '-'
  if (bytes === 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  const i = Math.floor(Math.log(bytes) / Math.log(1024))
  return (bytes / Math.pow(1024, i)).toFixed(2) + ' ' + units[i]
}

/**
 * 置信度枚举转中文展示文案
 * @param {string|null|undefined} confidence - 置信度级别（后端枚举名）
 * @returns {string} 中文标签，未知值原样返回，空值返回短横线
 */
type ConfidenceKey = keyof typeof CONFIDENCE_LABELS

export function confidenceLabel(confidence: string | null | undefined) {
  if (!confidence) return '-'
  return CONFIDENCE_LABELS[confidence as ConfidenceKey] || confidence
}

/**
 * 图例项：中文标签 + 颜色（供血缘图谱、设置页复用）
 * @returns {{ key: string, label: string, color: string }[]}
 */
export function confidenceLegendItems() {
  return Object.keys(CONFIDENCE_COLORS).map((key) => ({
    key,
    label: CONFIDENCE_LABELS[key as ConfidenceKey] || key,
    color: CONFIDENCE_COLORS[key as ConfidenceKey]
  }))
}

/**
 * 置信度对应的 Element Plus Tag type
 * @param {string} confidence - 置信度级别
 * @returns {string} Element Plus Tag type
 */
export function relationTagType(confidence: string) {
  return CONFIDENCE_TAG_TYPES[confidence as ConfidenceKey] || 'info'
}

export function confidenceColor(confidence: string) {
  return CONFIDENCE_COLORS[confidence as ConfidenceKey] || '#78909c'
}

/** 图谱边线宽 */
export function confidenceLineWidth(confidence: string | null | undefined) {
  if (!confidence) return 1.2
  return CONFIDENCE_LINE_WIDTH[confidence as ConfidenceKey] || 1.2
}

/** 解析来源中文 */
export function parseSourceLabel(parseSource: string | null | undefined) {
  if (!parseSource) return '-'
  return PARSE_SOURCE_LABELS[parseSource.toLowerCase()] || parseSource
}

type AuditStatusKey = keyof typeof AUDIT_STATUS_LABELS

/**
 * 解析列表行有效审核状态
 */
export function resolveAuditStatus(row: {
  confidence?: string | null
  fixAction?: string | null
}) {
  if (row.confidence === 'CONFLICT') {
    return (row.fixAction || 'PENDING') as AuditStatusKey
  }
  if (row.fixAction === 'APPLIED' || row.fixAction === 'REJECTED') {
    return row.fixAction as AuditStatusKey
  }
  return 'NOT_REQUIRED' as AuditStatusKey
}

/** 审核状态中文标签 */
export function auditStatusLabel(row: {
  confidence?: string | null
  fixAction?: string | null
}) {
  const key = resolveAuditStatus(row)
  return AUDIT_STATUS_LABELS[key] || key
}

/** 审核状态 Tag 类型 */
export function auditStatusTagType(row: {
  confidence?: string | null
  fixAction?: string | null
}) {
  const key = resolveAuditStatus(row)
  return {
    NOT_REQUIRED: 'info',
    PENDING: 'warning',
    APPLIED: 'success',
    REJECTED: 'info'
  }[key] || 'info'
}

/**
 * 图谱/Tooltip 用：来源 + 置信度组合文案
 */
export function formatConfidenceHint(
  confidence: string | null | undefined,
  parseSource: string | null | undefined
) {
  const parts = []
  const src = parseSourceLabel(parseSource)
  if (src !== '-') parts.push(src)
  const level = confidenceLabel(confidence)
  if (level !== '-') parts.push(level)
  return parts.length ? parts.join(' · ') : '-'
}
