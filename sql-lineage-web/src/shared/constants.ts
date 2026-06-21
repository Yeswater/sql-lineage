/**
 * 共享常量定义
 * <p>
 * 集中管理颜色映射、标签类型、方向选项等,
 * 避免在各组件中重复定义。
 */

/** 置信度中文标签（来源 + 等级，与后端 ConfidenceLevel 枚举 key 对应） */
export const CONFIDENCE_LABELS = {
  HYBRID: '混合·一致',
  PARSER_HIGH: '引擎·高',
  PARSER_MEDIUM: '引擎·中',
  AI_HIGH: 'AI·高',
  AI_MEDIUM: 'AI·中',
  AI_LOW: 'AI·低',
  CONFLICT: '冲突·待审'
}

/**
 * 置信度颜色（按解析来源分色系：引擎蓝 / AI 绿 / 混合紫 / 冲突红）
 * 与 docs/置信度与解析来源说明.md 一致
 */
export const CONFIDENCE_COLORS = {
  HYBRID: '#673ab7',
  PARSER_HIGH: '#1565c0',
  PARSER_MEDIUM: '#42a5f5',
  AI_HIGH: '#2e7d32',
  AI_MEDIUM: '#66bb6a',
  AI_LOW: '#ff9800',
  CONFLICT: '#e53935'
}

/** 图谱边线宽（按可靠程度） */
export const CONFIDENCE_LINE_WIDTH: Record<string, number> = {
  HYBRID: 2,
  PARSER_HIGH: 2,
  PARSER_MEDIUM: 1.5,
  AI_HIGH: 2,
  AI_MEDIUM: 1.5,
  AI_LOW: 1.2,
  CONFLICT: 1.2
}

/** 置信度标签类型映射（Element Plus Tag type） */
export const CONFIDENCE_TAG_TYPES = {
  HYBRID: 'warning',
  PARSER_HIGH: 'primary',
  PARSER_MEDIUM: '',
  AI_HIGH: 'success',
  AI_MEDIUM: 'success',
  AI_LOW: 'warning',
  CONFLICT: 'danger'
}

/** 解析来源中文（与后端 parseSource 字段对应） */
export const PARSE_SOURCE_LABELS: Record<string, string> = {
  parser: '解析引擎',
  ai: 'AI 推理',
  hybrid: '混合验证',
  unknown: '未知'
}

/** 列表审核状态（与后端 fixAction 筛选值对应） */
export const AUDIT_STATUS_LABELS: Record<string, string> = {
  NOT_REQUIRED: '无需审核',
  PENDING: '待审核',
  APPLIED: '已采纳',
  REJECTED: '已忽略'
}

/** 置信度筛选项（与表格展示一致） */
export const CONFIDENCE_FILTER_OPTIONS = Object.entries(CONFIDENCE_LABELS).map(([value, label]) => ({
  value,
  label
}))

/** 解析来源筛选项 */
export const PARSE_SOURCE_FILTER_OPTIONS = Object.entries(PARSE_SOURCE_LABELS).map(([value, label]) => ({
  value,
  label
}))

/** SQL 类型筛选项 */
export const SQL_TYPE_FILTER_OPTIONS = [
  { value: 'DDL', label: 'DDL' },
  { value: 'DML', label: 'DML' },
  { value: 'DQL', label: 'DQL' },
  { value: 'SELECT', label: 'SELECT' }
]

/** 审核状态筛选项 */
export const AUDIT_STATUS_FILTER_OPTIONS = Object.entries(AUDIT_STATUS_LABELS).map(([value, label]) => ({
  value,
  label
}))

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
