/**
 * 血缘节点 SQL 溯源：匹配节点、解析高亮区间（含后端字段缺失时的启发式回退）
 */

export interface AnalysisNodeProvenanceInput {
  id?: number
  tableName?: string
  alias?: string
  nodeType?: string
  statementIndex?: number | null
  sourceSqlSnippet?: string | null
  sqlOffsetStart?: number | null
  sqlOffsetEnd?: number | null
}

export interface SqlHighlightRange {
  start: number
  end: number
}

export interface NodeSqlProvenanceView {
  statementIndex: number
  statementLabel: string
  highlight: SqlHighlightRange | null
  snippetPreview: string
}

/** 按图谱点击表名匹配分析节点（兼容 alias 作为节点名） */
export function resolveAnalysisNodeByTableName(
  nodes: AnalysisNodeProvenanceInput[] = [],
  tableName: string
): AnalysisNodeProvenanceInput | undefined {
  if (!tableName) return undefined
  const exact = nodes.find(n => n.tableName === tableName)
  if (exact) return exact
  const byAlias = nodes.find(n => n.alias === tableName)
  if (byAlias) return byAlias
  const short = tableName.includes('.') ? tableName.split('.').pop()! : tableName
  return nodes.find(n => {
    const name = n.tableName || ''
    return name === short || name.endsWith(`.${short}`)
  })
}

/** 构建节点 SQL 溯源展示（优先 DB 字段，否则启发式） */
export function buildNodeSqlProvenanceView(
  node: AnalysisNodeProvenanceInput | undefined,
  fullSql: string
): NodeSqlProvenanceView | null {
  if (!node || !fullSql) return null

  const statementIndex = node.statementIndex ?? 0
  const backendHighlight = toHighlightRange(node.sqlOffsetStart, node.sqlOffsetEnd, fullSql.length)
  const fallbackHighlight = backendHighlight ?? locateInSql(fullSql, node)
  const snippet = (node.sourceSqlSnippet || '').trim()
    || extractStatementSnippet(fullSql, statementIndex)
    || fullSql.trim()

  return {
    statementIndex,
    statementLabel: `语句 #${statementIndex + 1}`,
    highlight: fallbackHighlight,
    snippetPreview: truncate(snippet, 160)
  }
}

function toHighlightRange(
  start?: number | null,
  end?: number | null,
  maxLen?: number
): SqlHighlightRange | null {
  if (start == null || end == null || start < 0 || end <= start) return null
  const cap = maxLen ?? Number.MAX_SAFE_INTEGER
  return { start, end: Math.min(end, cap) }
}

/** 启发式：在 SQL 中定位 alias / 表名 */
export function locateInSql(
  sql: string,
  node: AnalysisNodeProvenanceInput
): SqlHighlightRange | null {
  const terms = [node.alias, node.tableName].filter(Boolean) as string[]
  let best: { start: number; end: number; score: number } | null = null

  for (const term of terms) {
    const patterns: Array<{ re: RegExp; score: number }> = [
      { re: new RegExp(`\\bAS\\s+${escapeRegExp(term)}\\b`, 'i'), score: 100 },
      { re: new RegExp(`\\)\\s*${escapeRegExp(term)}\\b`), score: 95 },
      { re: new RegExp(`,\\s*${escapeRegExp(term)}\\b`), score: 80 },
      { re: new RegExp(`\\b${escapeRegExp(term)}\\b`), score: 40 }
    ]
    for (const { re, score } of patterns) {
      const m = re.exec(sql)
      if (m && (!best || score > best.score)) {
        best = { start: m.index, end: m.index + m[0].length, score }
      }
    }
  }
  return best ? { start: best.start, end: best.end } : null
}

/** 按分号拆分并返回指定语句（简化版，与后端 SqlSplitter 语义对齐） */
export function extractStatementSnippet(sql: string, statementIndex: number): string {
  const parts = splitStatements(sql)
  if (!parts.length) return sql.trim()
  return parts[statementIndex]?.text.trim() || parts[0].text.trim()
}

export function splitStatements(sql: string): Array<{ index: number; text: string; start: number }> {
  if (!sql?.trim()) return []
  const cleaned = sql
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/--[^\n\r]*/g, '')
  const chunks = cleaned.split(';').map(s => s.trim()).filter(Boolean)
  const result: Array<{ index: number; text: string; start: number }> = []
  let searchFrom = 0
  chunks.forEach((chunk, index) => {
    const text = `${chunk};`
    const prefix = text.substring(0, Math.min(32, text.length))
    let start = sql.indexOf(prefix, searchFrom)
    if (start < 0) start = searchFrom
    result.push({ index, text, start })
    searchFrom = start + text.length
  })
  return result
}

function escapeRegExp(text: string): string {
  return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

function truncate(text: string, max: number): string {
  const t = text.trim()
  if (t.length <= max) return t
  return `${t.slice(0, max)}…`
}
