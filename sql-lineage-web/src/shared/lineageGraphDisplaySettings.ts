/** 血缘图谱展示相关系统配置默认值 */

/** 是否在边上展示关系类型（insert / select 等） */
export const LINEAGE_GRAPH_SHOW_EDGE_TYPE_DEFAULT = true

/** 节点是否默认展示 schema.table 全名（如 ods.fees，否则仅 fees） */
export const LINEAGE_GRAPH_NODE_FULL_NAME_DEFAULT = false

export interface LineageGraphDisplayOptions {
  /** 是否在边上展示关系类型 */
  showEdgeType?: boolean
  /** 节点是否默认展示全名 */
  nodeFullName?: boolean
}

export const DEFAULT_LINEAGE_GRAPH_DISPLAY: LineageGraphDisplayOptions = {
  showEdgeType: LINEAGE_GRAPH_SHOW_EDGE_TYPE_DEFAULT,
  nodeFullName: LINEAGE_GRAPH_NODE_FULL_NAME_DEFAULT
}

/** 解析布尔型系统配置 */
export function parseBooleanConfigValue(value: string | null | undefined, defaultValue: boolean): boolean {
  if (value == null || value === '') return defaultValue
  return value === 'true'
}
