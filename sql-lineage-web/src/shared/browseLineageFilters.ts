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
