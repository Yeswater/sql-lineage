import api from './request'

export interface GlobalGraphNode {
  tableName: string
  degree?: number
}

export interface GlobalGraphEdge {
  sourceTable: string
  targetTable: string
  relationType: string
  confidence?: string
  parseSource?: string
}

export interface GlobalLineageGraphResult {
  nodes?: GlobalGraphNode[]
  edges?: GlobalGraphEdge[]
  summary?: string
}

/** 全局表级血缘图谱 */
export function fetchGlobalLineageGraph(datasourceId?: number | null) {
  return api.get<GlobalLineageGraphResult>('/sqllineage/browse/global-graph', {
    params: datasourceId ? { datasourceId } : {}
  })
}

/** 查询指定表参与列级血缘的列名（元数据树高亮） */
export function fetchLineageColumnsByTable(tableName: string) {
  return api.get<string[]>('/sqllineage/browse/lineage-columns', {
    params: { tableName }
  })
}
