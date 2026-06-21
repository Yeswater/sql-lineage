/** 结构化流程节点日志（与后端 FlowNodeLogHelper v=1 对齐） */
export interface FlowNodeStructuredLog {
  v?: number
  nodeId?: string
  nodeLabel?: string
  description?: string
  input?: {
    sqlChars?: number
    sqlText?: string
    sqlPreview?: string
  }
  output?: Record<string, unknown>
}

export interface RelationPreviewRow {
  sourceTable?: string
  sourceColumn?: string
  targetTable?: string
  targetColumn?: string
  relationType?: string
}

/** 解析 input_data / output_data，兼容旧版纯文本 */
export function parseFlowNodeLog(raw: string | undefined | null): FlowNodeStructuredLog | null {
  if (!raw || !raw.trim()) {
    return null
  }
  const trimmed = raw.trim()
  if (!trimmed.startsWith('{')) {
    return {
      v: 0,
      output: { message: trimmed }
    }
  }
  try {
    const parsed = JSON.parse(trimmed) as FlowNodeStructuredLog
    if (parsed && typeof parsed === 'object') {
      return parsed
    }
  } catch {
    return { v: 0, output: { message: trimmed } }
  }
  return { v: 0, output: { message: trimmed } }
}

export function relationPreviewRows(output: Record<string, unknown> | undefined): RelationPreviewRow[] {
  if (!output || !Array.isArray(output.relationsPreview)) {
    return []
  }
  return output.relationsPreview as RelationPreviewRow[]
}

/** 输出区常用字段的人性化标签 */
export const OUTPUT_FIELD_LABELS: Record<string, string> = {
  message: '说明',
  sqlMd5: 'SQL MD5',
  normalizedSqlChars: '规范化 SQL 字符数',
  normalizedSqlPreview: '规范化 SQL 预览',
  duplicate: '是否重复',
  tableCount: '表数量',
  tableNames: '表名列表',
  contextChars: '上下文字符数',
  hasSchema: '是否命中 Schema',
  contextPreview: '上下文预览',
  relationCount: '关系数量',
  sourceTableCount: '源表数量',
  targetTableCount: '目标表数量',
  summary: '分析摘要',
  sqlType: 'SQL 类型',
  confidence: '置信度',
  parseSource: '解析来源',
  parsedJsonChars: 'JSON 字符数',
  degraded: '是否降级',
  analysisId: '分析记录 ID',
  parseFailed: '解析失败',
  routeReason: '路由决策',
  complexityTier: '复杂度分级',
  agentView: 'Agent 观点'
}

/** Agent 协作观点结构 */
export interface AgentViewPayload {
  role?: string
  summary?: string
  relationCount?: number
  highlights?: string[]
}

/** 专用区块展示的 output 键（不进入 descriptions 表格） */
const SPECIAL_OUTPUT_KEYS = new Set([
  'relationsPreview',
  'parsedJson',
  'rawResponsePreview',
  'rawResponseJsonPreview',
  'rawResponseChars',
  'rawResponseFormat',
  'rawResponseTruncated',
  'parseFailed',
  'agentView'
])

export function isSpecialOutputKey(key: string): boolean {
  return SPECIAL_OUTPUT_KEYS.has(key)
}

export function parsedJsonText(output: Record<string, unknown> | undefined): string {
  if (!output?.parsedJson) return ''
  return String(output.parsedJson)
}

export function isParseFailedOutput(output: Record<string, unknown> | undefined): boolean {
  return output?.parseFailed === true
}

export function parseFailedRawText(output: Record<string, unknown> | undefined): string {
  if (!output?.rawResponsePreview) return ''
  return String(output.rawResponsePreview)
}

export function formatOutputValue(key: string, value: unknown): string {
  if (value == null || value === '') {
    return '-'
  }
  if (typeof value === 'boolean') {
    return value ? '是' : '否'
  }
  if (Array.isArray(value)) {
    return value.join(', ')
  }
  if (typeof value === 'object') {
    return JSON.stringify(value, null, 2)
  }
  return String(value)
}

/** 是否应渲染为大段预览文本（非专用区块） */
export function isPreviewTextKey(key: string): boolean {
  if (isSpecialOutputKey(key)) return false
  return key.endsWith('Preview') || key === 'contextPreview'
}
