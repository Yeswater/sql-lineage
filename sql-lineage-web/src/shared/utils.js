import dayjs from 'dayjs'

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
 * 置信度对应的 Element Plus Tag type
 * @param {string} confidence - 置信度级别
 * @returns {string} Element Plus Tag type
 */
export function relationTagType(confidence) {
  const typeMap = {
    HYBRID: 'warning',
    EXACT: 'success',
    HEURISTIC: 'warning',
    FUZZY: 'info',
    UNKNOWN: 'info'
  }
  return typeMap[confidence] || 'info'
}

/**
 * 置信度对应的颜色值
 * @param {string} confidence - 置信度级别
 * @returns {string} CSS 颜色值
 */
export function confidenceColor(confidence) {
  const colorMap = {
    HYBRID: '#673ab7',
    EXACT: '#4caf50',
    HEURISTIC: '#ff9800',
    FUZZY: '#2196f3',
    UNKNOWN: '#78909c'
  }
  return colorMap[confidence] || '#78909c'
}
