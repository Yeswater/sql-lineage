/**
 * 共享常量定义
 * <p>
 * 集中管理颜色映射、标签类型、方向选项等,
 * 避免在各组件中重复定义。
 */

/** 置信度中文标签（与后端 ConfidenceLevel 枚举 key 对应，仅用于展示） */
export const CONFIDENCE_LABELS = {
  HYBRID: '交叉验证',
  PARSER_HIGH: '引擎解析（高）',
  PARSER_MEDIUM: '引擎解析（中）',
  AI_HIGH: 'AI 分析（高）',
  AI_MEDIUM: 'AI 分析（中）',
  AI_LOW: 'AI 分析（低）',
  CONFLICT: '冲突待审'
}

/** 置信度颜色映射（与后端 ConfidenceLevel 七档对齐） */
export const CONFIDENCE_COLORS = {
  HYBRID: '#673ab7',
  PARSER_HIGH: '#4caf50',
  PARSER_MEDIUM: '#8bc34a',
  AI_HIGH: '#2196f3',
  AI_MEDIUM: '#03a9f4',
  AI_LOW: '#ff9800',
  CONFLICT: '#f44336'
}

/** 置信度标签类型映射（Element Plus Tag type） */
export const CONFIDENCE_TAG_TYPES = {
  HYBRID: 'warning',
  PARSER_HIGH: 'success',
  PARSER_MEDIUM: 'success',
  AI_HIGH: 'primary',
  AI_MEDIUM: 'info',
  AI_LOW: 'warning',
  CONFLICT: 'danger'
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
