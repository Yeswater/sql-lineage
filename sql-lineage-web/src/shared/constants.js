/**
 * 共享常量定义
 * <p>
 * 集中管理颜色映射、标签类型、方向选项等,
 * 避免在各组件中重复定义。
 */

/** 置信度颜色映射 */
export const CONFIDENCE_COLORS = {
  HYBRID: '#673ab7',        // 混合推导 — 深紫色
  EXACT: '#4caf50',         // 精确匹配 — 绿色
  HEURISTIC: '#ff9800',     // 启发式推导 — 橙色
  FUZZY: '#2196f3',         // 模糊匹配 — 蓝色
  UNKNOWN: '#78909c'        // 未知 — 蓝灰色
}

/** 置信度标签类型映射（Element Plus Tag type） */
export const CONFIDENCE_TAG_TYPES = {
  HYBRID: 'warning',
  EXACT: 'success',
  HEURISTIC: 'warning',
  FUZZY: 'info',
  UNKNOWN: 'info'
}

/** 血缘关系类型映射 */
export const RELATION_LABELS = {
  DIRECT: '直接依赖',
  INDIRECT: '间接依赖',
  CROSS_DATASET: '跨数据集',
  SELF: '自引用'
}

/** 关系方向选项 */
export const DIRECTION_OPTIONS = [
  { label: '上下游', value: 'both' },
  { label: '上游（溯源）', value: 'upstream' },
  { label: '下游（影响）', value: 'downstream' }
]

/** 默认血缘分析深度 */
export const DEFAULT_DEPTH = 10
