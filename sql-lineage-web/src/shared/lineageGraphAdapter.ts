/**
 * 血缘图谱数据适配：业务结构 → AntV G6 GraphData
 */

import { CONFIDENCE_COLORS, CONFIDENCE_LINE_WIDTH } from './constants'
import type { LineageGraphDisplayOptions } from './lineageGraphDisplaySettings'
import { DEFAULT_LINEAGE_GRAPH_DISPLAY } from './lineageGraphDisplaySettings'

function edgeStyleByConfidence(confidence?: string) {
  const stroke = confidence && CONFIDENCE_COLORS[confidence as keyof typeof CONFIDENCE_COLORS]
    ? CONFIDENCE_COLORS[confidence as keyof typeof CONFIDENCE_COLORS]
    : '#8c8c8c'
  const lineWidth = confidence && CONFIDENCE_LINE_WIDTH[confidence]
    ? CONFIDENCE_LINE_WIDTH[confidence]
    : 1.2
  return { stroke, lineWidth }
}

/** 分析/SQL 级图谱节点语义角色 */
export type AnalysisGraphNodeRole =
  | 'center'
  | 'upstream'
  | 'downstream'
  | 'baseline'
  | 'unlinked'
  | 'default'

/** 浏览/全局图谱节点圆点颜色（沿用系统色系，无矩形外框） */
function browseRoleDotColor(role: string, isCenter = false): string {
  if (isCenter) return '#fa8c16'
  if (role === 'upstream') return '#1677ff'
  if (role === 'downstream') return '#52c41a'
  if (role === 'baseline') return '#d48806'
  if (role === 'unlinked') return '#bfbfbf'
  return '#8c8c8c'
}

/** 全局图谱节点短标签（仅表名） */
export function globalTableShortLabel(tableName: string): string {
  if (!tableName) return ''
  return tableName.includes('.') ? tableName.split('.').pop()! : tableName
}

/** 解析节点展示标签：全名或短名 */
export function resolveTableNodeLabel(tableName: string, nodeFullName = false): string {
  if (!tableName) return ''
  return nodeFullName ? tableName : globalTableShortLabel(tableName)
}

function resolveDisplayOptions(display?: LineageGraphDisplayOptions): Required<LineageGraphDisplayOptions> {
  return {
    showEdgeType: display?.showEdgeType ?? DEFAULT_LINEAGE_GRAPH_DISPLAY.showEdgeType!,
    nodeFullName: display?.nodeFullName ?? DEFAULT_LINEAGE_GRAPH_DISPLAY.nodeFullName!
  }
}

/** 解析边上展示文案：表级为关系类型；字段级可含列映射 */
function resolveEdgeLabel(
  relationType?: string,
  sourceColumn?: string,
  targetColumn?: string,
  showEdgeType = true
): string {
  const columnLabel = sourceColumn && targetColumn ? `${sourceColumn} → ${targetColumn}` : ''
  const typeLabel = showEdgeType ? (relationType || '').trim() : ''
  if (columnLabel && typeLabel) return `${columnLabel} · ${typeLabel}`
  return columnLabel || typeLabel
}

/** 布局碰撞盒：圆点 + 右侧文字占位，避免标签堆叠 */
export function globalTableNodeLayoutSize(
  tableName: string,
  nodeFullName = false
): [number, number] {
  const label = resolveTableNodeLabel(tableName, nodeFullName)
  const width = Math.min(Math.max(label.length * 7 + 32, 72), 168)
  return [width, 28]
}

/** 全局图谱初始坐标：高度数节点靠中心，其余黄金角螺旋散开 */
function assignGlobalInitialPositions(
  tableNames: string[],
  degreeMap: Map<string, number>,
  canvasWidth: number,
  canvasHeight: number
): Map<string, { x: number; y: number }> {
  const positions = new Map<string, { x: number; y: number }>()
  if (!tableNames.length) return positions

  const cx = canvasWidth / 2
  const cy = canvasHeight / 2
  const sorted = [...tableNames].sort(
    (a, b) => (degreeMap.get(b) || 0) - (degreeMap.get(a) || 0)
  )
  const maxRadius = Math.min(canvasWidth, canvasHeight) * 0.42
  const golden = Math.PI * (3 - Math.sqrt(5))

  sorted.forEach((name, index) => {
    if (index === 0) {
      positions.set(name, { x: cx, y: cy })
      return
    }
    const ratio = index / sorted.length
    const radius = maxRadius * Math.sqrt(ratio)
    const angle = index * golden
    positions.set(name, {
      x: cx + radius * Math.cos(angle),
      y: cy + radius * Math.sin(angle)
    })
  })
  return positions
}

/** 圆点 + 右侧文字标签样式 */
function buildBrowseDotNodeStyle(
  tableName: string,
  role: AnalysisGraphNodeRole | 'center' | 'upstream' | 'downstream' | 'default',
  x?: number,
  y?: number,
  nodeFullName = false
): Record<string, unknown> {
  const isCenter = role === 'center'
  const isUnlinked = role === 'unlinked'
  const isBaseline = role === 'baseline'
  const color = browseRoleDotColor(role, isCenter)
  const label = resolveTableNodeLabel(tableName, nodeFullName)
  const style: Record<string, unknown> = {
    size: isCenter ? 8 : isUnlinked ? 5 : 6,
    fill: isBaseline ? '#fff7e6' : color,
    stroke: color,
    lineWidth: isBaseline ? 1.5 : 1,
    labelText: label || tableName,
    labelPlacement: 'right',
    labelOffsetX: 8,
    labelFill: isUnlinked ? '#8c8c8c' : '#434343',
    labelFontSize: isCenter ? 12 : 11,
    labelFontWeight: isCenter ? 600 : 400,
    opacity: isUnlinked ? 0.72 : 1
  }
  if (isBaseline) {
    style.lineDash = [3, 2]
  }
  if (x !== undefined && y !== undefined) {
    style.x = x
    style.y = y
  }
  return style
}

/** 从字段关系收集至少参与一条边的表名 */
export function collectLinkedTablesFromRelations(
  relations: Array<{ sourceTable?: string; targetTable?: string }> = []
): Set<string> {
  const linked = new Set<string>()
  relations.forEach(relation => {
    if (relation.sourceTable) linked.add(relation.sourceTable)
    if (relation.targetTable) linked.add(relation.targetTable)
  })
  return linked
}

export interface GlobalGraphNodeInput {
  tableName?: string
  degree?: number
}

export interface G6GraphPayload {
  nodes: Array<Record<string, unknown>>
  edges: Array<Record<string, unknown>>
  /** browse 模式中心节点 ID，供聚焦 */
  centerNodeId?: string
}

export interface AnalysisNodeInput {
  tableName?: string
  alias?: string
  nodeType?: string
  columns?: string
  confidence?: string
  statementIndex?: number | null
  sourceSqlSnippet?: string | null
  sqlOffsetStart?: number | null
  sqlOffsetEnd?: number | null
}

export interface AnalysisRelationInput {
  sourceTable?: string
  sourceColumn?: string
  targetTable?: string
  targetColumn?: string
  relationType?: string
  confidence?: string
  parseSource?: string
}

export interface BrowseTableNodeInput {
  tableName?: string
  relationType?: string
  depth?: number
}

export interface BrowseTableEdgeInput {
  sourceTable?: string
  targetTable?: string
  relationType?: string
  confidence?: string
  parseSource?: string
}

export interface BrowseColumnRelationInput {
  sourceTable?: string
  sourceColumn?: string
  targetTable?: string
  targetColumn?: string
  relationType?: string
  confidence?: string
  parseSource?: string
}

/** 解析 SQL 分析图谱中未连线的表（含解析节点与基线，排除已出现在 relation 中的表） */
export function collectUnlinkedAnalysisTables(
  nodes: AnalysisNodeInput[] = [],
  relations: AnalysisRelationInput[] = [],
  baselineNodes: AnalysisNodeInput[] = []
): string[] {
  const linked = collectLinkedTablesFromRelations(relations)
  const names = new Set<string>()
  nodes.forEach(node => {
    if (node.tableName && !linked.has(node.tableName)) {
      names.add(node.tableName)
    }
  })
  baselineNodes.forEach(node => {
    if (node.tableName && !linked.has(node.tableName)) {
      names.add(node.tableName)
    }
  })
  return Array.from(names).sort()
}

/** 表名转 G6 节点 ID（一表一节点） */
export function browseTableNodeId(tableName: string): string {
  return `table::${tableName.replace(/[^a-zA-Z0-9_.-]/g, '_')}`
}

function analysisNodeId(tableName: string, nodeType: string, alias?: string): string {
  if (nodeType === 'target') return `target::${tableName.replace(/[^a-zA-Z0-9_.-]/g, '_')}`
  const key = alias || tableName
  return `${nodeType || 'source'}::${key.replace(/[^a-zA-Z0-9_.-]/g, '_')}`
}

/** 格式化对象路径，避免 schema 与 table 重复 */
export function formatBrowseObjectPath(schemaName: string, tableName: string, columnName = ''): string {
  if (!tableName) return ''
  let path = tableName
  if (schemaName && !tableName.startsWith(`${schemaName}.`)) {
    path = `${schemaName}.${tableName}`
  }
  if (columnName) {
    path = `${path}.${columnName}`
  }
  return path
}

function parseColumns(columns?: string): string[] {
  if (!columns) return []
  const trimmed = columns.trim()
  if (trimmed.startsWith('[')) {
    try {
      const parsed = JSON.parse(trimmed)
      return (parsed || []).map((c: { name?: string }) => c.name || '').filter(Boolean)
    } catch {
      return []
    }
  }
  return trimmed.split(',').map(c => c.trim()).filter(Boolean)
}

function nodeStyleByType(nodeType: string, isCenter = false) {
  if (isCenter) {
    return { fill: '#fff7e6', stroke: '#fa8c16', lineWidth: 3 }
  }
  if (nodeType === 'upstream') {
    return { fill: '#e6f4ff', stroke: '#1677ff' }
  }
  if (nodeType === 'downstream') {
    return { fill: '#f6ffed', stroke: '#52c41a' }
  }
  if (nodeType === 'source' || nodeType === 'baseline') {
    return { fill: '#e3f2fd', stroke: '#1565c0' }
  }
  if (nodeType === 'target') {
    return { fill: '#e8f5ed', stroke: '#2e7d32' }
  }
  return { fill: '#f5f5f5', stroke: '#8c8c8c' }
}

function buildLabel(tableName: string, columns: string[] = []): string {
  if (!columns.length) return tableName
  const preview = columns.slice(0, 4).join(', ')
  const suffix = columns.length > 4 ? '…' : ''
  return `${tableName}\n${preview}${suffix}`
}

function classifyBrowseRole(
  tableName: string,
  centerTable: string,
  upstreamNames: Set<string>,
  downstreamNames: Set<string>
): 'center' | 'upstream' | 'downstream' {
  if (tableName === centerTable) return 'center'
  if (upstreamNames.has(tableName)) return 'upstream'
  if (downstreamNames.has(tableName)) return 'downstream'
  return 'downstream'
}

/**
 * SQL 分析详情 → G6 数据（一表一节点、圆点星型布局，与表级浏览规则一致）
 */
export function toG6AnalysisGraph(
  nodes: AnalysisNodeInput[] = [],
  relations: AnalysisRelationInput[] = [],
  baselineNodes: AnalysisNodeInput[] = [],
  display: LineageGraphDisplayOptions = DEFAULT_LINEAGE_GRAPH_DISPLAY,
  canvasWidth = 960,
  canvasHeight = 520
): G6GraphPayload {
  const { showEdgeType, nodeFullName } = resolveDisplayOptions(display)

  const sourceTables = new Set<string>()
  const targetTables = new Set<string>()
  const baselineTables = new Set<string>()

  nodes.forEach(n => {
    if (!n.tableName) return
    if (n.nodeType === 'target') targetTables.add(n.tableName)
    else sourceTables.add(n.tableName)
  })
  baselineNodes.forEach(b => {
    if (b.tableName) baselineTables.add(b.tableName)
  })
  relations.forEach(r => {
    if (r.sourceTable) sourceTables.add(r.sourceTable)
    if (r.targetTable) targetTables.add(r.targetTable)
  })

  const involved = new Set<string>([
    ...sourceTables,
    ...targetTables,
    ...baselineTables
  ])
  if (!involved.size) return { nodes: [], edges: [] }

  const linkedTables = collectLinkedTablesFromRelations(relations)

  /** 中心表：优先唯一目标表，否则入度最高的目标表 */
  let centerTable = ''
  if (targetTables.size === 1) {
    centerTable = [...targetTables][0]
  } else if (targetTables.size > 1) {
    const inDegree = new Map<string, number>()
    relations.forEach(r => {
      if (r.targetTable) {
        inDegree.set(r.targetTable, (inDegree.get(r.targetTable) || 0) + 1)
      }
    })
    centerTable = [...targetTables].sort(
      (a, b) => (inDegree.get(b) || 0) - (inDegree.get(a) || 0)
    )[0]
  } else {
    centerTable = [...sourceTables][0] || [...involved][0]
  }

  const upstreamNames = new Set<string>()
  const downstreamNames = new Set<string>()
  const unlinkedNames = new Set<string>()
  const baselineOnlyNames = new Set<string>()

  const resolveAnalysisRole = (tableName: string): AnalysisGraphNodeRole => {
    if (tableName === centerTable) return 'center'
    if (!linkedTables.has(tableName)) {
      return baselineTables.has(tableName) ? 'baseline' : 'unlinked'
    }
    const isSource = sourceTables.has(tableName)
    const isTarget = targetTables.has(tableName)
    if (isSource && !isTarget) return 'upstream'
    if (isTarget && !isSource) return 'downstream'
    if (isSource && isTarget) return 'downstream'
    return 'upstream'
  }

  involved.forEach(name => {
    if (name === centerTable) return
    const role = resolveAnalysisRole(name)
    if (role === 'baseline') baselineOnlyNames.add(name)
    else if (role === 'unlinked') unlinkedNames.add(name)
    else if (role === 'upstream') upstreamNames.add(name)
    else if (role === 'downstream') downstreamNames.add(name)
  })

  const cx = canvasWidth / 2
  const cy = canvasHeight / 2
  const minDim = Math.min(canvasWidth, canvasHeight)
  const satelliteCount = Math.max(involved.size - 1, 1)
  const radius = Math.min(minDim * 0.38 + satelliteCount * 2, minDim * 0.44)

  const upList = [
    ...Array.from(upstreamNames),
    ...Array.from(unlinkedNames),
    ...Array.from(baselineOnlyNames)
  ]
  const downList = Array.from(downstreamNames)

  const arcPositions = (count: number, startRad: number, endRad: number) => {
    if (count <= 0) return [] as Array<{ x: number; y: number }>
    if (count === 1) {
      const mid = (startRad + endRad) / 2
      return [{ x: cx + radius * Math.cos(mid), y: cy + radius * Math.sin(mid) }]
    }
    const step = (endRad - startRad) / (count - 1)
    return Array.from({ length: count }, (_, i) => {
      const angle = startRad + step * i
      return { x: cx + radius * Math.cos(angle), y: cy + radius * Math.sin(angle) }
    })
  }

  const nodeMap = new Map<string, Record<string, unknown>>()

  const upsertNode = (
    tableName: string,
    role: AnalysisGraphNodeRole,
    x: number,
    y: number
  ) => {
    const id = browseTableNodeId(tableName)
    if (nodeMap.has(id)) return id
    nodeMap.set(id, {
      id,
      data: {
        label: tableName,
        tableName,
        nodeType: role,
        isCenter: role === 'center',
        isUnlinked: role === 'unlinked',
        isBaseline: role === 'baseline',
        searchText: tableName
      },
      style: buildBrowseDotNodeStyle(tableName, role, x, y, nodeFullName)
    })
    return id
  }

  upsertNode(centerTable, 'center', cx, cy)
  arcPositions(upList.length, Math.PI * 0.55, Math.PI * 1.45)
    .forEach((pos, i) => upsertNode(upList[i], resolveAnalysisRole(upList[i]), pos.x, pos.y))
  arcPositions(downList.length, -Math.PI * 0.45, Math.PI * 0.45)
    .forEach((pos, i) => upsertNode(downList[i], resolveAnalysisRole(downList[i]), pos.x, pos.y))

  const edgeKeys = new Set<string>()
  const edges: Array<Record<string, unknown>> = []

  relations.forEach((r, idx) => {
    if (!r.sourceTable || !r.targetTable) return
    const sourceId = browseTableNodeId(r.sourceTable)
    const targetId = browseTableNodeId(r.targetTable)
    if (!nodeMap.has(sourceId)) {
      upsertNode(r.sourceTable, resolveAnalysisRole(r.sourceTable), cx - radius * 0.5, cy)
    }
    if (!nodeMap.has(targetId)) {
      upsertNode(r.targetTable, resolveAnalysisRole(r.targetTable), cx + radius * 0.5, cy)
    }
    const label = resolveEdgeLabel(r.relationType, r.sourceColumn, r.targetColumn, showEdgeType)
    const edgeKey = `${sourceId}->${targetId}::${r.sourceColumn || ''}->${r.targetColumn || ''}::${r.relationType || ''}`
    if (edgeKeys.has(edgeKey)) return
    edgeKeys.add(edgeKey)
    const edgeStyle = edgeStyleByConfidence(r.confidence)
    edges.push({
      id: `analysis-edge-${idx}-${edgeKeys.size}`,
      source: sourceId,
      target: targetId,
      data: {
        relationType: r.relationType,
        label,
        confidence: r.confidence,
        parseSource: r.parseSource
      },
      style: {
        labelText: label,
        labelFontSize: 10,
        labelFill: edgeStyle.stroke,
        endArrow: true,
        stroke: edgeStyle.stroke,
        lineWidth: edgeStyle.lineWidth
      }
    })
  })

  return {
    nodes: Array.from(nodeMap.values()),
    edges,
    centerNodeId: browseTableNodeId(centerTable)
  }
}

/**
 * 血缘浏览·全局表级 → 力导向布局（圆点节点 + 置信度边）
 */
export function toG6GlobalTableGraph(
  nodes: GlobalGraphNodeInput[] = [],
  tableEdges: BrowseTableEdgeInput[] = [],
  highlightTable = '',
  canvasWidth = 960,
  canvasHeight = 520,
  display: LineageGraphDisplayOptions = DEFAULT_LINEAGE_GRAPH_DISPLAY
): G6GraphPayload {
  const { showEdgeType, nodeFullName } = resolveDisplayOptions(display)
  const tableNames = new Set<string>()
  const degreeMap = new Map<string, number>()
  nodes.forEach(n => {
    if (n.tableName) {
      tableNames.add(n.tableName)
      if (n.degree != null) {
        degreeMap.set(n.tableName, n.degree)
      }
    }
  })
  tableEdges.forEach(e => {
    if (e.sourceTable) {
      tableNames.add(e.sourceTable)
      degreeMap.set(e.sourceTable, (degreeMap.get(e.sourceTable) || 0) + 1)
    }
    if (e.targetTable) {
      tableNames.add(e.targetTable)
      degreeMap.set(e.targetTable, (degreeMap.get(e.targetTable) || 0) + 1)
    }
  })

  if (!tableNames.size) {
    return { nodes: [], edges: [] }
  }

  const initialPositions = assignGlobalInitialPositions(
    Array.from(tableNames),
    degreeMap,
    canvasWidth,
    canvasHeight
  )

  const g6Nodes = Array.from(tableNames).map(name => {
    const isCenter = highlightTable && name === highlightTable
    const role = isCenter ? 'center' : 'default'
    const pos = initialPositions.get(name)
    const dotStyle = buildBrowseDotNodeStyle(name, role, pos?.x, pos?.y, nodeFullName)
    return {
      id: browseTableNodeId(name),
      data: {
        label: name,
        tableName: name,
        shortLabel: resolveTableNodeLabel(name, nodeFullName),
        nodeType: role,
        isCenter,
        searchText: name,
        layoutSize: globalTableNodeLayoutSize(name, nodeFullName)
      },
      style: dotStyle
    }
  })

  const edges: Array<Record<string, unknown>> = []
  tableEdges.forEach((e, idx) => {
    if (!e.sourceTable || !e.targetTable) return
    if (!tableNames.has(e.sourceTable) || !tableNames.has(e.targetTable)) return
    const edgeStyle = edgeStyleByConfidence(e.confidence)
    const edgeLabel = resolveEdgeLabel(e.relationType, undefined, undefined, showEdgeType)
    edges.push({
      id: `global-edge-${idx}`,
      source: browseTableNodeId(e.sourceTable),
      target: browseTableNodeId(e.targetTable),
      data: {
        relationType: e.relationType,
        confidence: e.confidence,
        parseSource: e.parseSource
      },
      style: {
        labelText: edgeLabel,
        labelFontSize: 10,
        labelFill: edgeStyle.stroke,
        endArrow: true,
        stroke: edgeStyle.stroke,
        lineWidth: edgeStyle.lineWidth
      }
    })
  })

  const centerNodeId = highlightTable ? browseTableNodeId(highlightTable) : undefined
  return { nodes: g6Nodes, edges, centerNodeId }
}

/**
 * 血缘浏览·表级 → 星型布局（中心表在圆心，上下游沿圆弧分布）
 */
export function toG6BrowseTableGraph(
  centerTable: string,
  upstream: BrowseTableNodeInput[] = [],
  downstream: BrowseTableNodeInput[] = [],
  tableEdges: BrowseTableEdgeInput[] = [],
  canvasWidth = 960,
  canvasHeight = 520,
  options: { spokeWhenEmpty?: boolean; display?: LineageGraphDisplayOptions } = {}
): G6GraphPayload {
  const { spokeWhenEmpty = true, display = DEFAULT_LINEAGE_GRAPH_DISPLAY } = options
  const { showEdgeType, nodeFullName } = resolveDisplayOptions(display)
  if (!centerTable) return { nodes: [], edges: [] }

  const upstreamNames = new Set(
    upstream.map(t => t.tableName).filter((n): n is string => !!n && n !== centerTable)
  )
  const downstreamNames = new Set(
    downstream.map(t => t.tableName).filter((n): n is string => !!n && n !== centerTable)
  )

  const involved = new Set<string>([centerTable, ...upstreamNames, ...downstreamNames])
  tableEdges.forEach(e => {
    if (e.sourceTable) involved.add(e.sourceTable)
    if (e.targetTable) involved.add(e.targetTable)
  })
  upstreamNames.delete(centerTable)
  downstreamNames.delete(centerTable)

  const cx = canvasWidth / 2
  const cy = canvasHeight / 2
  const minDim = Math.min(canvasWidth, canvasHeight)
  const satelliteCount = Math.max(involved.size - 1, 1)
  const radius = Math.min(minDim * 0.38 + satelliteCount * 2, minDim * 0.44)

  const upList = Array.from(upstreamNames)
  const downList = Array.from(downstreamNames)
  const otherList = Array.from(involved).filter(
    name => name !== centerTable && !upstreamNames.has(name) && !downstreamNames.has(name)
  )

  const nodeMap = new Map<string, Record<string, unknown>>()

  const upsertBrowseNode = (tableName: string, role: 'center' | 'upstream' | 'downstream', x: number, y: number) => {
    const id = browseTableNodeId(tableName)
    const isCenter = role === 'center'
    nodeMap.set(id, {
      id,
      data: { label: tableName, tableName, nodeType: role, isCenter, searchText: tableName },
      style: buildBrowseDotNodeStyle(tableName, role, x, y, nodeFullName)
    })
    return id
  }

  /** 在圆弧上均匀分布节点坐标 */
  const arcPositions = (count: number, startRad: number, endRad: number) => {
    if (count <= 0) return [] as Array<{ x: number; y: number }>
    if (count === 1) {
      const mid = (startRad + endRad) / 2
      return [{ x: cx + radius * Math.cos(mid), y: cy + radius * Math.sin(mid) }]
    }
    const step = (endRad - startRad) / (count - 1)
    return Array.from({ length: count }, (_, i) => {
      const angle = startRad + step * i
      return { x: cx + radius * Math.cos(angle), y: cy + radius * Math.sin(angle) }
    })
  }

  upsertBrowseNode(centerTable, 'center', cx, cy)

  // 上游：左侧半圆；下游：右侧半圆；其余：下方小弧，避免重叠
  const upPositions = arcPositions(upList.length, Math.PI * 0.55, Math.PI * 1.45)
  upList.forEach((name, i) => upsertBrowseNode(name, 'upstream', upPositions[i].x, upPositions[i].y))

  const downPositions = arcPositions(downList.length, -Math.PI * 0.45, Math.PI * 0.45)
  downList.forEach((name, i) => upsertBrowseNode(name, 'downstream', downPositions[i].x, downPositions[i].y))

  const otherPositions = arcPositions(otherList.length, Math.PI * 0.15, Math.PI * 0.85)
  otherList.forEach((name, i) => {
    const role = classifyBrowseRole(name, centerTable, upstreamNames, downstreamNames)
    upsertBrowseNode(name, role, otherPositions[i].x, otherPositions[i].y)
  })

  const edges: Array<Record<string, unknown>> = []
  tableEdges.forEach((e, idx) => {
    if (!e.sourceTable || !e.targetTable) return
    if (!involved.has(e.sourceTable) || !involved.has(e.targetTable)) return
    const sourceId = browseTableNodeId(e.sourceTable)
    const targetId = browseTableNodeId(e.targetTable)
    const edgeStyle = edgeStyleByConfidence(e.confidence)
    const edgeLabel = resolveEdgeLabel(e.relationType, undefined, undefined, showEdgeType)
    edges.push({
      id: `browse-edge-${idx}`,
      source: sourceId,
      target: targetId,
      data: {
        relationType: e.relationType,
        confidence: e.confidence,
        parseSource: e.parseSource
      },
      style: {
        labelText: edgeLabel,
        labelFontSize: 10,
        labelFill: edgeStyle.stroke,
        endArrow: true,
        stroke: edgeStyle.stroke,
        lineWidth: edgeStyle.lineWidth
      }
    })
  })

  // 无边时仍连中心到各卫星，呈现星型辐射（边类型筛选等场景下关闭）
  if (!edges.length && spokeWhenEmpty) {
    Array.from(involved)
      .filter(name => name !== centerTable)
      .forEach((name, idx) => {
        edges.push({
          id: `browse-spoke-${idx}`,
          source: browseTableNodeId(centerTable),
          target: browseTableNodeId(name),
          style: {
            endArrow: true,
            stroke: '#bfbfbf',
            lineWidth: 1,
            lineDash: [4, 4]
          }
        })
      })
  }

  return {
    nodes: Array.from(nodeMap.values()),
    edges,
    centerNodeId: browseTableNodeId(centerTable)
  }
}

/**
 * 血缘浏览·字段级 → 星型布局，高亮当前表及选中列
 */
export function toG6BrowseColumnGraph(
  columnRelations: BrowseColumnRelationInput[] = [],
  centerTable = '',
  centerColumn = '',
  canvasWidth = 960,
  canvasHeight = 520,
  display: LineageGraphDisplayOptions = DEFAULT_LINEAGE_GRAPH_DISPLAY
): G6GraphPayload {
  const { showEdgeType, nodeFullName } = resolveDisplayOptions(display)
  if (!columnRelations.length || !centerTable) {
    return { nodes: [], edges: [] }
  }

  const tableColumns = new Map<string, Set<string>>()
  const upstreamTables = new Set<string>()
  const downstreamTables = new Set<string>()

  columnRelations.forEach(relation => {
    if (relation.sourceTable && relation.sourceColumn) {
      if (!tableColumns.has(relation.sourceTable)) tableColumns.set(relation.sourceTable, new Set())
      tableColumns.get(relation.sourceTable)!.add(relation.sourceColumn)
    }
    if (relation.targetTable && relation.targetColumn) {
      if (!tableColumns.has(relation.targetTable)) tableColumns.set(relation.targetTable, new Set())
      tableColumns.get(relation.targetTable)!.add(relation.targetColumn)
    }
    if (
      relation.targetTable === centerTable
      && relation.targetColumn === centerColumn
      && relation.sourceTable
    ) {
      upstreamTables.add(relation.sourceTable)
    }
    if (
      relation.sourceTable === centerTable
      && relation.sourceColumn === centerColumn
      && relation.targetTable
    ) {
      downstreamTables.add(relation.targetTable)
    }
  })

  if (!tableColumns.has(centerTable)) {
    return { nodes: [], edges: [] }
  }
  if (centerColumn) {
    tableColumns.get(centerTable)!.add(centerColumn)
  }

  upstreamTables.delete(centerTable)
  downstreamTables.delete(centerTable)

  const cx = canvasWidth / 2
  const cy = canvasHeight / 2
  const minDim = Math.min(canvasWidth, canvasHeight)
  const satelliteCount = Math.max(tableColumns.size - 1, 1)
  const radius = Math.min(minDim * 0.42 + satelliteCount * 4, minDim * 0.48)

  const upList = Array.from(upstreamTables)
  const downList = Array.from(downstreamTables)
  const otherList = Array.from(tableColumns.keys()).filter(
    name => name !== centerTable && !upstreamTables.has(name) && !downstreamTables.has(name)
  )

  const nodeMap = new Map<string, Record<string, unknown>>()

  const arcPositions = (count: number, startRad: number, endRad: number) => {
    if (count <= 0) return [] as Array<{ x: number; y: number }>
    if (count === 1) {
      const mid = (startRad + endRad) / 2
      return [{ x: cx + radius * Math.cos(mid), y: cy + radius * Math.sin(mid) }]
    }
    const step = (endRad - startRad) / (count - 1)
    return Array.from({ length: count }, (_, i) => {
      const angle = startRad + step * i
      return { x: cx + radius * Math.cos(angle), y: cy + radius * Math.sin(angle) }
    })
  }

  const upsertColumnNode = (
    tableName: string,
    role: 'center' | 'upstream' | 'downstream',
    x: number,
    y: number
  ) => {
    const id = browseTableNodeId(tableName)
    const columns = Array.from(tableColumns.get(tableName) || [])
    const isCenter = role === 'center'
    const tableLabel = resolveTableNodeLabel(tableName, nodeFullName)
    const columnPreview = columns.slice(0, 2).join(', ')
    const label = isCenter && centerColumn
      ? `${tableLabel}.${centerColumn}`
      : isCenter
        ? `${tableLabel}${columnPreview ? `\n${columnPreview}` : ''}`
        : tableLabel

    const dotStyle = buildBrowseDotNodeStyle(tableName, role, x, y, nodeFullName)
    nodeMap.set(id, {
      id,
      data: {
        label: tableName,
        tableName,
        nodeType: role,
        isCenter,
        centerColumn: isCenter ? centerColumn : '',
        columnHint: isCenter ? columnPreview : '',
        searchText: tableName
      },
      style: {
        ...dotStyle,
        labelText: label,
        labelWordWrap: isCenter,
        labelMaxWidth: isCenter ? 160 : 120,
        labelOffsetX: isCenter ? 10 : 8
      }
    })
    return id
  }

  upsertColumnNode(centerTable, 'center', cx, cy)
  arcPositions(upList.length, Math.PI * 0.55, Math.PI * 1.45)
    .forEach((pos, i) => upsertColumnNode(upList[i], 'upstream', pos.x, pos.y))
  arcPositions(downList.length, -Math.PI * 0.45, Math.PI * 0.45)
    .forEach((pos, i) => upsertColumnNode(downList[i], 'downstream', pos.x, pos.y))
  arcPositions(otherList.length, Math.PI * 0.15, Math.PI * 0.85)
    .forEach((pos, i) => {
      const tableName = otherList[i]
      const role = upstreamTables.has(tableName)
        ? 'upstream'
        : downstreamTables.has(tableName) ? 'downstream' : 'downstream'
      upsertColumnNode(tableName, role, pos.x, pos.y)
    })

  const edges: Array<Record<string, unknown>> = []
  columnRelations.forEach((relation, idx) => {
    if (!relation.sourceTable || !relation.targetTable) return
    const sourceId = browseTableNodeId(relation.sourceTable)
    const targetId = browseTableNodeId(relation.targetTable)
    if (!nodeMap.has(sourceId) || !nodeMap.has(targetId)) return
    const label = resolveEdgeLabel(
      relation.relationType,
      relation.sourceColumn,
      relation.targetColumn,
      showEdgeType
    )
    const edgeStyle = edgeStyleByConfidence(relation.confidence)
    edges.push({
      id: `column-edge-${idx}`,
      source: sourceId,
      target: targetId,
      data: {
        relationType: relation.relationType,
        label,
        confidence: relation.confidence,
        parseSource: relation.parseSource
      },
      style: {
        labelText: label,
        labelFontSize: 10,
        labelFill: edgeStyle.stroke,
        endArrow: true,
        stroke: edgeStyle.stroke,
        lineWidth: edgeStyle.lineWidth
      }
    })
  })

  return {
    nodes: Array.from(nodeMap.values()),
    edges,
    centerNodeId: browseTableNodeId(centerTable)
  }
}
