import dayjs from 'dayjs'
import { CONFIDENCE_COLORS, CONFIDENCE_LABELS, CONFIDENCE_TAG_TYPES } from './constants'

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
export function formatTime(time, format = 'YYYY-MM-DD HH:mm:ss') {
  if (!time) return '-'
  return dayjs(time).format(format)
}

/**
 * 格式化文件大小（Bytes → 可读字符串）
 * @param {number|null|undefined} bytes - 字节数
 * @returns {string} 可读文件大小字符串
 */
export function formatSize(bytes) {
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
export function confidenceLabel(confidence) {
  if (!confidence) return '-'
  return CONFIDENCE_LABELS[confidence] || confidence
}

/**
 * 图例项：中文标签 + 颜色（供血缘图谱、设置页复用）
 * @returns {{ key: string, label: string, color: string }[]}
 */
export function confidenceLegendItems() {
  return Object.keys(CONFIDENCE_COLORS).map((key) => ({
    key,
    label: CONFIDENCE_LABELS[key] || key,
    color: CONFIDENCE_COLORS[key]
  }))
}

/**
 * 置信度对应的 Element Plus Tag type
 * @param {string} confidence - 置信度级别
 * @returns {string} Element Plus Tag type
 */
export function relationTagType(confidence) {
  return CONFIDENCE_TAG_TYPES[confidence] || 'info'
}

/**
 * 置信度对应的颜色值
 * @param {string} confidence - 置信度级别
 * @returns {string} CSS 颜色值
 */
export function confidenceColor(confidence) {
  return CONFIDENCE_COLORS[confidence] || '#78909c'
}
