/** 血缘图谱滚轮缩放灵敏度下限 */
export const GRAPH_WHEEL_SENSITIVITY_MIN = 0.3

/** 血缘图谱滚轮缩放灵敏度上限 */
export const GRAPH_WHEEL_SENSITIVITY_MAX = 3

/** 血缘图谱滚轮缩放灵敏度默认值 */
export const GRAPH_WHEEL_SENSITIVITY_DEFAULT = 1

/** 限制灵敏度在合法区间 */
export function clampGraphWheelSensitivity(value: number): number {
  return Math.min(GRAPH_WHEEL_SENSITIVITY_MAX, Math.max(GRAPH_WHEEL_SENSITIVITY_MIN, value))
}

/** 解析系统配置中的灵敏度字符串 */
export function parseGraphWheelSensitivity(raw: string | number | undefined): number {
  const num = typeof raw === 'number' ? raw : parseFloat(String(raw ?? ''))
  if (Number.isNaN(num)) return GRAPH_WHEEL_SENSITIVITY_DEFAULT
  return clampGraphWheelSensitivity(num)
}

/** 根据灵敏度计算工具栏按钮缩放步长（灵敏度 1.0 时约 1.2 倍） */
export function graphZoomStepBySensitivity(sensitivity: number): number {
  const s = clampGraphWheelSensitivity(sensitivity)
  return 1 + 0.2 * s
}
