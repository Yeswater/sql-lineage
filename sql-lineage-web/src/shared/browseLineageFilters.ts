/**
 * 血缘浏览：视图模式 / 深度过滤
 */

import type {
  BrowseColumnRelationInput,
  BrowseTableEdgeInput,
  BrowseTableNodeInput
} from './lineageGraphAdapter'

export type BrowseDirection = 'both' | 'upstream' | 'downstream'

const DIRECTION_LABEL: Record<BrowseDirection, string> = {
  both: '双向',
  upstream: '仅上游',
  downstream: '仅下游'
}

/** 视图模式中文标签 */
export function browseDirectionLabel(direction: string): string {
  return DIRECTION_LABEL[direction as BrowseDirection] || direction
}

/** 按深度过滤表节点 */
export function filterBrowseTableNodesByDepth(
  nodes: BrowseTableNodeInput[] = [],
  maxDepth: number
): BrowseTableNodeInput[] {
  return nodes.filter(node => (node.depth ?? 1) <= maxDepth)
}

/** 按视图模式取上游/下游表节点（含深度） */
export function filterBrowseTablesForGraph(
  upstream: BrowseTableNodeInput[] = [],
  downstream: BrowseTableNodeInput[] = [],
  direction: BrowseDirection | string,
  maxDepth: number
): { upstream: BrowseTableNodeInput[]; downstream: BrowseTableNodeInput[] } {
  const up = direction === 'downstream'
    ? []
    : filterBrowseTableNodesByDepth(upstream, maxDepth)
  const down = direction === 'upstream'
    ? []
    : filterBrowseTableNodesByDepth(downstream, maxDepth)
  return { upstream: up, downstream: down }
}

/** 过滤表级边：两端表均须在 involved 集合内 */
export function filterBrowseTableEdges(
  edges: BrowseTableEdgeInput[] = [],
  involvedTables: Set<string>
): BrowseTableEdgeInput[] {
  return edges.filter(
    edge => edge.sourceTable
      && edge.targetTable
      && involvedTables.has(edge.sourceTable)
      && involvedTables.has(edge.targetTable)
  )
}

/** 规范化边/关系类型（空值归为 unknown） */
export function normalizeRelationType(relationType?: string): string {
  const value = (relationType || '').trim()
  return value || 'unknown'
}

/** 边类型是否在筛选集合内；未选任何类型时视为全部通过 */
export function isRelationTypeAllowed(
  relationType: string | undefined,
  selectedTypes: string[] | null | undefined
): boolean {
  if (!selectedTypes?.length) return true
  return selectedTypes.includes(normalizeRelationType(relationType))
}

/** 按边类型过滤（前端本地筛选，不触发 API） */
export function filterEdgesByRelationTypes<T extends { relationType?: string }>(
  edges: T[] = [],
  selectedTypes: string[] = []
): T[] {
  if (!selectedTypes.length) return edges
  return edges.filter(edge => isRelationTypeAllowed(edge.relationType, selectedTypes))
}

/** 从表级边收集涉及的表名 */
export function collectTablesFromTableEdges(
  edges: Array<{ sourceTable?: string; targetTable?: string }> = []
): Set<string> {
  const tables = new Set<string>()
  edges.forEach(edge => {
    if (edge.sourceTable) tables.add(edge.sourceTable)
    if (edge.targetTable) tables.add(edge.targetTable)
  })
  return tables
}

/** 全局图：按边类型仅保留匹配边及其端点节点 */
export function pruneGlobalGraphByEdgeTypes<
  N extends { tableName?: string },
  E extends { sourceTable?: string; targetTable?: string; relationType?: string }
>(
  nodes: N[] = [],
  edges: E[] = [],
  selectedTypes: string[] = []
): { nodes: N[]; edges: E[] } {
  if (!selectedTypes.length) return { nodes, edges }
  const edgesFiltered = filterEdgesByRelationTypes(edges, selectedTypes)
  const involved = collectTablesFromTableEdges(edgesFiltered)
  if (!involved.size) return { nodes: [], edges: [] }
  return {
    nodes: nodes.filter(node => node.tableName && involved.has(node.tableName)),
    edges: edgesFiltered
  }
}

/** 表级聚焦图：按边类型仅保留匹配边及其端点表（含当前中心表） */
export function pruneBrowseTableGraphByEdgeTypes(
  centerTable: string,
  upstream: BrowseTableNodeInput[] = [],
  downstream: BrowseTableNodeInput[] = [],
  tableEdges: BrowseTableEdgeInput[] = [],
  selectedTypes: string[] = []
): {
  centerTable: string
  upstream: BrowseTableNodeInput[]
  downstream: BrowseTableNodeInput[]
  tableEdges: BrowseTableEdgeInput[]
} {
  if (!selectedTypes.length) {
    return { centerTable, upstream, downstream, tableEdges }
  }
  const tableEdgesFiltered = filterEdgesByRelationTypes(tableEdges, selectedTypes)
  const involved = collectTablesFromTableEdges(tableEdgesFiltered)
  if (!involved.size || !centerTable || !involved.has(centerTable)) {
    return { centerTable: '', upstream: [], downstream: [], tableEdges: [] }
  }
  const keepNode = (node: BrowseTableNodeInput) =>
    !!node.tableName && involved.has(node.tableName)
  return {
    centerTable,
    upstream: upstream.filter(keepNode),
    downstream: downstream.filter(keepNode),
    tableEdges: tableEdgesFiltered
  }
}

/** 字段级图：按边类型过滤后，关系即子图（节点由关系推导） */
export function pruneColumnRelationsByEdgeTypes(
  relations: BrowseColumnRelationInput[] = [],
  selectedTypes: string[] = []
): BrowseColumnRelationInput[] {
  return filterEdgesByRelationTypes(relations, selectedTypes)
}


/** 从边/关系列表收集可选边类型 */
export function collectRelationTypes(
  ...groups: Array<Array<{ relationType?: string }> | undefined>
): string[] {
  const types = new Set<string>()
  groups.forEach(group => {
    group?.forEach(item => types.add(normalizeRelationType(item.relationType)))
  })
  return Array.from(types).sort()
}

/** 按视图模式过滤列级关系（以当前表.列 为锚点） */
export function filterColumnRelationsByDirection(
  relations: BrowseColumnRelationInput[] = [],
  centerTable: string,
  centerColumn: string,
  direction: BrowseDirection | string
): BrowseColumnRelationInput[] {
  if (!centerTable || !centerColumn) return relations
  const anchorTable = centerTable
  const anchorColumn = centerColumn

  return relations.filter(relation => {
    const isUpstream = relation.targetTable === anchorTable
      && relation.targetColumn === anchorColumn
    const isDownstream = relation.sourceTable === anchorTable
      && relation.sourceColumn === anchorColumn
    if (direction === 'upstream') return isUpstream
    if (direction === 'downstream') return isDownstream
    return isUpstream || isDownstream
  })
}

export interface BrowseListRow {
  direction: 'upstream' | 'downstream'
  directionText: string
  tableName: string
  depth: number
  relationType: string
}

/** 构建上下游列表行（与 DataBrowser 列表一致） */
export function buildBrowseListRows(
  upstream: BrowseTableNodeInput[] = [],
  downstream: BrowseTableNodeInput[] = [],
  direction: BrowseDirection | string,
  maxDepth: number
): BrowseListRow[] {
  const { upstream: up, downstream: down } = filterBrowseTablesForGraph(
    upstream,
    downstream,
    direction,
    maxDepth
  )
  return [
    ...up.map(item => ({
      direction: 'upstream' as const,
      directionText: '▲ 上游',
      tableName: String(item.tableName || ''),
      depth: Number(item.depth ?? 1),
      relationType: String(item.relationType || '')
    })),
    ...down.map(item => ({
      direction: 'downstream' as const,
      directionText: '▼ 下游',
      tableName: String(item.tableName || ''),
      depth: Number(item.depth ?? 1),
      relationType: String(item.relationType || '')
    }))
  ]
}
