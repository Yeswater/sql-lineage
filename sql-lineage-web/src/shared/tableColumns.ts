/**
 * 表格列宽常量 — 与 frontend-ui-consistency.mdc §3.3 对齐
 * 固定 width 列：短语义、低信息密度
 * min-width 列：可变内容；每表仅一个主弹性列用 COL_MIN.summary / desc
 */

/** 固定宽度列（width） */
export const COL = {
  /** 序号 */
  seq: 60,
  /** SQL 类型 */
  type: 76,
  /** 置信度 / 解析来源 */
  confidence: 96,
  parseSource: 90,
  /** 审核 / 状态 tag */
  status: 88,
  /** 冲突信息（低信息密度，禁止 min-width） */
  conflict: 100,
  /** 任务 ID（中等长度标识符） */
  taskId: 130,
  /** 时间戳 */
  time: 160,
  /** 箭头分隔 */
  arrow: 24,
  /** 关系类型（select / expression 等） */
  relationType: 88,
  /** 置信度（关系级） */
  relationConfidence: 76,
  /** 解析来源（关系级） */
  relationParseSource: 72,
  /** 操作列 */
  actions: 190,
  /** 开关 / 计数 badge */
  switch: 72,
  callCount: 90,
  /** 数据源 */
  datasource: 100,
  /** 行数 / 列数 */
  count: 80
} as const

/** 最小宽度列（min-width）— 主弹性列取最大值 */
export const COL_MIN = {
  /** 主弹性列：摘要、描述等长文本 */
  summary: 220,
  desc: 240,
  /** 表名（含 schema.table） */
  tableName: 140,
  /** 列名 / 字段名 */
  columnName: 90,
  /** Tool 名称等中等标识符 */
  toolName: 140,
  /** SQL 片段预览 */
  sqlSnippet: 260,
  /** 错误信息 */
  errorMessage: 200,
  /** 连接串 */
  connection: 120,
  /** 名称（通用） */
  name: 160
} as const

/** 血缘关系表标准列宽（源表/源列/目标表/目标列） */
export const LINEAGE_REL_COL = {
  sourceTable: COL_MIN.tableName,
  sourceColumn: COL_MIN.columnName,
  targetTable: COL_MIN.tableName,
  targetColumn: COL_MIN.columnName,
  arrow: COL.arrow,
  relationType: COL.relationType,
  confidence: COL.relationConfidence,
  parseSource: COL.relationParseSource
} as const
