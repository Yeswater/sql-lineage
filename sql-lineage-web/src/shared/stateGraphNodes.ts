/** StateGraph 节点定义 */
export interface StateGraphNodeDef {
  nodeName: string
  label: string
  x: number
  y: number
}

/** 有向边（含 Vue Flow 连接点） */
export interface StateGraphEdgeDef {
  from: string
  to: string
  sourceHandle?: string
  targetHandle?: string
  label?: string
}

/** 流程节点（API / WebSocket） */
export interface FlowNodeRecord {
  id?: number | string
  taskId?: string
  analysisId?: number
  nodeName: string
  nodeStatus?: string
  nodeOrder?: number
  inputData?: string
  outputData?: string
  errorMessage?: string
  startedAt?: string
  completedAt?: string
  durationMs?: number
}

/** 节点业务数据（Vue Flow data 与选中态共用） */
export interface StateGraphNodeData {
  label: string
  nodeName: string
  nodeStatus: string
  onActivePath: boolean
  nodeOrder?: number
  inputData?: string
  outputData?: string
  errorMessage?: string
  startedAt?: string
  completedAt?: string
  durationMs?: number
}

/** Vue Flow 边扩展 */
export interface VueFlowGraphEdge {
  id: string
  source: string
  target: string
  sourceHandle?: string
  targetHandle?: string
  type: 'step'
  label?: string
  animated: boolean
  selectable: boolean
  focusable: boolean
  style: Record<string, string | number>
  markerEnd: { type: string; color: string; width?: number; height?: number }
  data: { onActivePath: boolean }
}

/** Vue Flow 节点 */
export interface VueFlowGraphNode {
  id: string
  type: 'stateGraph'
  position: { x: number; y: number }
  data: StateGraphNodeData
  draggable: boolean
  selectable: boolean
}

export interface VueFlowGraphLayout {
  nodes: VueFlowGraphNode[]
  edges: VueFlowGraphEdge[]
}

const COL_STEP = 112
const ORIGIN_X = 0
const ROW_MAIN = 200
const ROW_TOP = 72
const ROW_AI = 8

function colX(index: number): number {
  return ORIGIN_X + index * COL_STEP
}

function place(col: number, row: 'main' | 'top' | 'ai'): { x: number; y: number } {
  const y = row === 'main' ? ROW_MAIN : row === 'top' ? ROW_TOP : ROW_AI
  return { x: colX(col), y }
}

/** 固定拓扑坐标（Vue Flow 负责正交路由） */
export const STATE_GRAPH_NODES: StateGraphNodeDef[] = [
  { nodeName: '__start__', label: 'START', ...place(0, 'main') },
  { nodeName: 'normalize_sql', label: '规范化', ...place(1, 'main') },
  { nodeName: 'check_duplicate', label: '去重', ...place(2, 'main') },
  { nodeName: 'extract_tables', label: '提取表', ...place(3, 'top') },
  { nodeName: 'build_context', label: '上下文', ...place(4, 'top') },
  { nodeName: 'parser_analyze', label: '解析器', ...place(5, 'top') },
  { nodeName: 'ai_analyze', label: 'AI分析', ...place(6, 'ai') },
  { nodeName: 'parse_response', label: '解析响应', ...place(7, 'ai') },
  { nodeName: 'fusion_result', label: '融合', ...place(8, 'top') },
  { nodeName: 'persist_result', label: '持久化', ...place(9, 'top') },
  { nodeName: '__end__', label: 'END', ...place(10, 'main') }
]

export const STATE_GRAPH_EDGES: StateGraphEdgeDef[] = [
  { from: '__start__', to: 'normalize_sql', sourceHandle: 'right', targetHandle: 'left' },
  { from: 'normalize_sql', to: 'check_duplicate', sourceHandle: 'right', targetHandle: 'left' },
  {
    from: 'check_duplicate',
    to: 'extract_tables',
    sourceHandle: 'top-out',
    targetHandle: 'bottom-in',
    label: '不重复'
  },
  {
    from: 'check_duplicate',
    to: '__end__',
    sourceHandle: 'bottom-out',
    targetHandle: 'bottom-in',
    label: '重复跳过'
  },
  { from: 'extract_tables', to: 'build_context', sourceHandle: 'right', targetHandle: 'left' },
  { from: 'build_context', to: 'parser_analyze', sourceHandle: 'right', targetHandle: 'left' },
  {
    from: 'parser_analyze',
    to: 'ai_analyze',
    sourceHandle: 'top-out',
    targetHandle: 'bottom-in',
    label: '启用AI'
  },
  {
    from: 'parser_analyze',
    to: 'fusion_result',
    sourceHandle: 'right',
    targetHandle: 'left',
    label: '无AI'
  },
  { from: 'ai_analyze', to: 'parse_response', sourceHandle: 'right', targetHandle: 'left', label: 'AI响应' },
  {
    from: 'ai_analyze',
    to: 'fusion_result',
    sourceHandle: 'bottom-out',
    targetHandle: 'top-in',
    label: '跳过解析'
  },
  {
    from: 'parse_response',
    to: 'fusion_result',
    sourceHandle: 'bottom-out',
    targetHandle: 'top-in'
  },
  { from: 'fusion_result', to: 'persist_result', sourceHandle: 'right', targetHandle: 'left' },
  {
    from: 'persist_result',
    to: '__end__',
    sourceHandle: 'bottom-out',
    targetHandle: 'left'
  }
]

function statusOf(name: string, actual: Map<string, FlowNodeRecord>, activePath: string[]): string {
  const hit = actual.get(name)
  let status = 'PENDING'
  if (hit?.nodeStatus && hit.nodeStatus !== 'PENDING') {
    status = hit.nodeStatus
  } else if (name === '__start__') {
    const first = actual.get('normalize_sql')
    status = first && first.nodeStatus !== 'PENDING' ? 'COMPLETED' : 'PENDING'
  } else if (name === '__end__') {
    const end = actual.get('__end__')
    if (end?.nodeStatus) {
      status = end.nodeStatus
    } else if (isInferredEndReached(actual)) {
      status = 'COMPLETED'
    }
  } else {
    status = hit?.nodeStatus || 'PENDING'
  }

  const endReached = isInferredEndReached(actual)
  if (endReached && name !== '__end__' && activePath.includes(name)) {
    if (status === 'RUNNING' || status === 'PENDING') {
      return hit?.nodeStatus === 'SKIPPED' ? 'SKIPPED' : 'COMPLETED'
    }
  }
  return status
}

function isVisited(name: string, actual: Map<string, FlowNodeRecord>): boolean {
  const s = actual.get(name)?.nodeStatus
  return !!s && s !== 'PENDING'
}

function isInferredEndReached(actual: Map<string, FlowNodeRecord>): boolean {
  const end = actual.get('__end__')
  if (end && (end.nodeStatus === 'COMPLETED' || end.nodeStatus === 'SKIPPED')) {
    return true
  }
  const persist = actual.get('persist_result')
  if (persist?.nodeStatus === 'COMPLETED') {
    return true
  }
  const dup = actual.get('check_duplicate')
  if (dup?.nodeStatus === 'SKIPPED' && !isVisited('extract_tables', actual)) {
    return true
  }
  return false
}

export function computeActivePath(actual: FlowNodeRecord[]): string[] {
  const map = new Map<string, FlowNodeRecord>()
  for (const n of actual) {
    if (n?.nodeName && n.nodeName !== 'BATCH_START') {
      map.set(n.nodeName, n)
    }
  }

  const defaultMain = [
    '__start__', 'normalize_sql', 'check_duplicate', 'extract_tables', 'build_context',
    'parser_analyze', 'ai_analyze', 'parse_response', 'fusion_result', 'persist_result', '__end__'
  ]

  if (!isVisited('normalize_sql', map) && !isVisited('check_duplicate', map)) {
    return defaultMain
  }

  const path: string[] = ['__start__', 'normalize_sql', 'check_duplicate']

  if (map.get('check_duplicate')?.nodeStatus === 'SKIPPED' && !isVisited('extract_tables', map)) {
    path.push('__end__')
    return path
  }

  path.push('extract_tables', 'build_context', 'parser_analyze')

  if (isVisited('parse_response', map)) {
    path.push('ai_analyze', 'parse_response', 'fusion_result')
  } else if (isVisited('ai_analyze', map)) {
    path.push('ai_analyze')
    if (map.get('ai_analyze')?.nodeStatus === 'SKIPPED' || isVisited('fusion_result', map)) {
      path.push('fusion_result')
    } else if (!isVisited('parse_response', map) && isVisited('fusion_result', map)) {
      path.push('fusion_result')
    } else {
      path.push('parse_response', 'fusion_result')
    }
  } else if (isVisited('fusion_result', map) && !isVisited('ai_analyze', map)) {
    path.push('fusion_result')
  } else if (!isVisited('fusion_result', map)) {
    path.push('ai_analyze', 'parse_response', 'fusion_result')
  }

  if (!path.includes('fusion_result')) {
    path.push('fusion_result')
  }
  path.push('persist_result', '__end__')
  return path
}

function edgeOnPath(from: string, to: string, path: string[]): boolean {
  for (let i = 0; i < path.length - 1; i++) {
    if (path[i] === from && path[i + 1] === to) return true
  }
  return false
}

/** 构建 Vue Flow 图（血缘图仍用 D3，流程图专用 Vue Flow） */
export function buildVueFlowGraph(actual: FlowNodeRecord[]): VueFlowGraphLayout {
  const actualMap = new Map<string, FlowNodeRecord>()
  for (const n of actual) {
    if (n?.nodeName && n.nodeName !== 'BATCH_START') {
      actualMap.set(n.nodeName, n)
    }
  }

  const activePath = computeActivePath(actual)
  const pathSet = new Set(activePath)

  const nodes: VueFlowGraphNode[] = STATE_GRAPH_NODES.map((def) => {
    const hit = actualMap.get(def.nodeName)
    return {
      id: def.nodeName,
      type: 'stateGraph',
      position: { x: def.x, y: def.y },
      draggable: false,
      selectable: true,
      data: {
        label: def.label,
        nodeName: def.nodeName,
        nodeStatus: statusOf(def.nodeName, actualMap, activePath),
        onActivePath: pathSet.has(def.nodeName),
        nodeOrder: hit?.nodeOrder,
        inputData: hit?.inputData,
        outputData: hit?.outputData,
        errorMessage: hit?.errorMessage,
        startedAt: hit?.startedAt,
        completedAt: hit?.completedAt,
        durationMs: hit?.durationMs
      }
    }
  })

  const edges: VueFlowGraphEdge[] = STATE_GRAPH_EDGES.map((e) => {
    const onActivePath = edgeOnPath(e.from, e.to, activePath)
    const stroke = onActivePath ? '#606266' : '#dcdfe6'
    return {
      id: `${e.from}->${e.to}`,
      source: e.from,
      target: e.to,
      sourceHandle: e.sourceHandle,
      targetHandle: e.targetHandle,
      type: 'step',
      label: onActivePath ? e.label : undefined,
      animated: false,
      selectable: false,
      focusable: false,
      style: {
        stroke,
        strokeWidth: onActivePath ? 2 : 1.5,
        strokeDasharray: onActivePath ? '0' : '5 4'
      },
      markerEnd: {
        type: 'arrowclosed' as const,
        color: onActivePath ? '#606266' : '#c0c4cc',
        width: 16,
        height: 16
      },
      data: { onActivePath }
    }
  })

  return { nodes, edges }
}

/** @deprecated 兼容旧引用，请使用 buildVueFlowGraph */
export function buildStateGraphLayout(actual: FlowNodeRecord[]) {
  return buildVueFlowGraph(actual)
}

export function nodeDisplayLabel(nodeName: string): string {
  const hit = STATE_GRAPH_NODES.find((n) => n.nodeName === nodeName)
  return hit?.label ?? nodeName
}

export const GRAPH_NODE_WIDTH = 88
export const GRAPH_NODE_HEIGHT = 48
