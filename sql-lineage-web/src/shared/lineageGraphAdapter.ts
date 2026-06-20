/**
 * 血缘图谱数据适配：业务结构 → AntV G6 GraphData
 */

import { CONFIDENCE_COLORS, CONFIDENCE_LINE_WIDTH } from './constants'

function edgeStyleByConfidence(confidence?: string) {
  const stroke = confidence && CONFIDENCE_COLORS[confidence as keyof typeof CONFIDENCE_COLORS]
    ? CONFIDENCE_COLORS[confidence as keyof typeof CONFIDENCE_COLORS]
    : '#8c8c8c'
  const lineWidth = confidence && CONFIDENCE_LINE_WIDTH[confidence]
    ? CONFIDENCE_LINE_WIDTH[confidence]
    : 1.2
  return { stroke, lineWidth }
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
 * SQL 分析详情 / 实时血缘 → G6 数据
 */
export function toG6AnalysisGraph(
  nodes: AnalysisNodeInput[] = [],
  relations: AnalysisRelationInput[] = [],
  baselineNodes: AnalysisNodeInput[] = []
): G6GraphPayload {
  const nodeMap = new Map<string, Record<string, unknown>>()

  const upsertNode = (tableName: string, alias: string, nodeType: string, columns: string[] = []) => {
    const id = analysisNodeId(tableName, nodeType, alias)
    if (nodeMap.has(id)) return id
    const style = nodeStyleByType(nodeType)
    nodeMap.set(id, {
      id,
      data: { label: buildLabel(tableName, columns), tableName, nodeType },
      style: {
        size: [200, Math.max(40, 28 + Math.min(columns.length, 4) * 14)],
        radius: 6,
        labelText: buildLabel(tableName, columns),
        labelFill: style.stroke,
        labelFontSize: 11,
        labelMaxWidth: 190,
        labelWordWrap: true,
        fill: style.fill,
        stroke: style.stroke,
        lineWidth: 1.5
      }
    })
    return id
  }

  nodes.forEach(n => {
    if (!n.tableName) return
    upsertNode(n.tableName, n.alias || '', n.nodeType || 'source', parseColumns(n.columns))
  })

  baselineNodes.forEach(b => {
    if (!b.tableName) return
    upsertNode(b.tableName, b.alias || '', 'baseline', parseColumns(b.columns))
  })

  const edges: Array<Record<string, unknown>> = []
  relations.forEach((r, idx) => {
    if (!r.sourceTable || !r.targetTable) return
    const sourceId = analysisNodeId(r.sourceTable, 'source')
    const targetId = analysisNodeId(r.targetTable, 'target')
    if (!nodeMap.has(sourceId)) {
      upsertNode(r.sourceTable, '', 'source', r.sourceColumn ? [r.sourceColumn] : [])
    }
    if (!nodeMap.has(targetId)) {
      upsertNode(r.targetTable, '', 'target', r.targetColumn ? [r.targetColumn] : [])
    }
    const label = r.sourceColumn && r.targetColumn
      ? `${r.sourceColumn} → ${r.targetColumn}`
      : (r.relationType || '')
    const edgeStyle = edgeStyleByConfidence(r.confidence)
    edges.push({
      id: `edge-${idx}-${sourceId}-${targetId}`,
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

  return { nodes: Array.from(nodeMap.values()), edges }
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
  canvasHeight = 520
): G6GraphPayload {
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
    const style = nodeStyleByType(role, isCenter)
    const shortLabel = tableName.includes('.') ? tableName.split('.').pop() : tableName
    nodeMap.set(id, {
      id,
      data: { label: tableName, tableName, nodeType: role, isCenter, searchText: tableName },
      style: {
        x,
        y,
        size: isCenter ? [200, 44] : [180, 36],
        radius: isCenter ? 8 : 6,
        labelText: isCenter ? `▶ ${shortLabel}` : shortLabel,
        labelFill: style.stroke,
        labelFontSize: isCenter ? 12 : 11,
        labelFontWeight: isCenter ? 600 : 400,
        labelMaxWidth: isCenter ? 190 : 170,
        fill: style.fill,
        stroke: style.stroke,
        lineWidth: style.lineWidth,
        shadowBlur: isCenter ? 8 : 0,
        shadowColor: isCenter ? 'rgba(250,140,22,0.35)' : 'transparent'
      }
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
        labelText: e.relationType || '',
        labelFontSize: 10,
        labelFill: edgeStyle.stroke,
        endArrow: true,
        stroke: edgeStyle.stroke,
        lineWidth: edgeStyle.lineWidth
      }
    })
  })

  // 无边时仍连中心到各卫星，呈现星型辐射
  if (!edges.length) {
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
  canvasHeight = 520
): G6GraphPayload {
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
    tableColumns.set(centerTable, new Set(centerColumn ? [centerColumn] : []))
  } else if (centerColumn) {
    tableColumns.get(centerTable)!.add(centerColumn)
  }

  upstreamTables.delete(centerTable)
  downstreamTables.delete(centerTable)

  const cx = canvasWidth / 2
  const cy = canvasHeight / 2
  const minDim = Math.min(canvasWidth, canvasHeight)
  const satelliteCount = Math.max(tableColumns.size - 1, 1)
  const radius = Math.min(minDim * 0.38 + satelliteCount * 2, minDim * 0.44)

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
    const style = nodeStyleByType(role, isCenter)
    const shortTable = tableName.includes('.') ? tableName.split('.').pop() : tableName
    const columnPreview = columns.slice(0, 4).join(', ')
    const label = isCenter && centerColumn
      ? `▶ ${shortTable}\n${centerColumn}${columns.length > 1 ? ` (+${columns.length - 1})` : ''}`
      : `${shortTable}\n${columnPreview}${columns.length > 4 ? '…' : ''}`

    nodeMap.set(id, {
      id,
      data: {
        label: tableName,
        tableName,
        nodeType: role,
        isCenter,
        centerColumn: isCenter ? centerColumn : ''
      },
      style: {
        x,
        y,
        size: isCenter ? [220, 52] : [200, Math.max(44, 28 + Math.min(columns.length, 3) * 12)],
        radius: isCenter ? 8 : 6,
        labelText: label,
        labelFill: style.stroke,
        labelFontSize: isCenter ? 12 : 11,
        labelFontWeight: isCenter ? 600 : 400,
        labelMaxWidth: isCenter ? 210 : 190,
        labelWordWrap: true,
        fill: style.fill,
        stroke: style.stroke,
        lineWidth: style.lineWidth,
        shadowBlur: isCenter ? 8 : 0,
        shadowColor: isCenter ? 'rgba(250,140,22,0.35)' : 'transparent'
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
    const label = relation.sourceColumn && relation.targetColumn
      ? `${relation.sourceColumn} → ${relation.targetColumn}`
      : (relation.relationType || '')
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
