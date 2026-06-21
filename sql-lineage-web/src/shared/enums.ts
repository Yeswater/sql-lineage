/**
 * 分析模式枚举（与后端 AnalyzeMode 对齐）
 */
export const AnalyzeMode = {
  HYBRID: 'HYBRID',
  PARSER_ONLY: 'PARSER_ONLY',
  AI_ONLY: 'AI_ONLY',
  AUTO: 'AUTO'
} as const

export type AnalyzeModeValue = (typeof AnalyzeMode)[keyof typeof AnalyzeMode]

/**
 * Schema 推断列校验状态
 */
export const SchemaValidationStatus = {
  OK: 'OK',
  WARN: 'WARN',
  CONFLICT: 'CONFLICT'
} as const

export type SchemaValidationStatusValue = (typeof SchemaValidationStatus)[keyof typeof SchemaValidationStatus]
