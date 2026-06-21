import { defineStore } from 'pinia'
import { ref, computed, watch } from 'vue'
import api from '../api/request'
import {
  fetchGlobalLineageGraph,
  type GlobalLineageGraphResult
} from '../api/lineageBrowse'

const STORAGE_KEY = 'sqllineage.lineageBrowse.v1'

/** 单次拉取最大深度，视图切换时在前端按 depth 过滤 */
export const BROWSE_FETCH_MAX_DEPTH = 20

interface BrowseTableNode {
  depth: number
  [key: string]: unknown
}

interface BrowseResult {
  upstream?: BrowseTableNode[]
  downstream?: BrowseTableNode[]
  tableEdges?: Array<{
    sourceTable: string
    targetTable: string
    relationType: string
    confidence?: string
    parseSource?: string
  }>
  columnRelations?: Array<{
    sourceTable: string
    sourceColumn: string
    targetTable: string
    targetColumn: string
    relationType: string
    confidence?: string
    parseSource?: string
  }>
}

interface PersistedBrowseState {
  datasourceId?: number | null
  schemaName?: string
  tableName?: string
  columnName?: string
  direction?: string
  depth?: number
  edgeTypeFilter?: string[]
  /** 全局图谱是否展示无血缘边的孤立表 */
  showGlobalIsolatedNodes?: boolean
  /** 全局图谱连通分量锚点表（空表示不过滤） */
  globalAnchorTable?: string
}

function loadPersisted(): PersistedBrowseState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) return {}
    return JSON.parse(raw) as PersistedBrowseState
  } catch {
    return {}
  }
}

function savePersisted(state: PersistedBrowseState) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state))
  } catch {
    // 忽略存储失败
  }
}

const persisted = loadPersisted()

/**
 * 血缘浏览状态管理 Store
 */
export const useLineageBrowseStore = defineStore('lineageBrowse', () => {
  const tableName = ref(persisted.tableName || '')
  const columnName = ref(persisted.columnName || '')
  const datasourceId = ref<number | null>(persisted.datasourceId ?? null)
  const schemaName = ref(persisted.schemaName || '')
  const direction = ref(persisted.direction || 'both')
  const depth = ref(persisted.depth ?? 10)
  /** 边类型筛选（空数组表示全部） */
  const edgeTypeFilter = ref<string[]>(persisted.edgeTypeFilter || [])
  /** 全局图谱：是否展示无任何血缘边的孤立表 */
  const showGlobalIsolatedNodes = ref(persisted.showGlobalIsolatedNodes === true)
  /** 全局图谱：连通分量锚点表（空表示展示全部连通分量） */
  const globalAnchorTable = ref(persisted.globalAnchorTable || '')
  const loading = ref(false)
  const globalLoading = ref(false)
  const result = ref<BrowseResult | null>(null)
  const globalGraph = ref<GlobalLineageGraphResult | null>(null)
  const error = ref<string | null>(null)
  const globalError = ref<string | null>(null)

  const upstreamCount = computed(() => result.value?.upstream?.length ?? 0)
  const downstreamCount = computed(() => result.value?.downstream?.length ?? 0)
  const directUpstream = computed(() => result.value?.upstream?.filter(t => t.depth === 1).length ?? 0)
  const indirectUpstream = computed(() => upstreamCount.value - directUpstream.value)
  const totalUpstream = computed(() => upstreamCount.value)
  const directDownstream = computed(() => result.value?.downstream?.filter(t => t.depth === 1).length ?? 0)
  const indirectDownstream = computed(() => downstreamCount.value - directDownstream.value)
  const totalDownstream = computed(() => downstreamCount.value)

  const columnRelations = computed(() => result.value?.columnRelations ?? [])

  const hasTableFocus = computed(() => !!tableName.value)

  watch(
    [datasourceId, schemaName, tableName, columnName, direction, depth, edgeTypeFilter, showGlobalIsolatedNodes, globalAnchorTable],
    () => {
      savePersisted({
        datasourceId: datasourceId.value,
        schemaName: schemaName.value,
        tableName: tableName.value,
        columnName: columnName.value,
        direction: direction.value,
        depth: depth.value,
        edgeTypeFilter: edgeTypeFilter.value,
        showGlobalIsolatedNodes: showGlobalIsolatedNodes.value,
        globalAnchorTable: globalAnchorTable.value
      })
    },
    { deep: true }
  )

  async function fetchGlobalGraph() {
    if (!datasourceId.value) {
      globalGraph.value = null
      globalError.value = '请先选择数据源'
      return
    }
    globalLoading.value = true
    globalError.value = null
    try {
      globalGraph.value = await fetchGlobalLineageGraph(datasourceId.value)
    } catch (err: unknown) {
      globalError.value = err instanceof Error ? err.message : '加载全局图谱失败'
      globalGraph.value = null
    } finally {
      globalLoading.value = false
    }
  }

  async function fetchLineage() {
    if (!tableName.value) {
      error.value = '请选择或输入表名'
      return
    }
    loading.value = true
    error.value = null
    try {
      const params: Record<string, string | number> = {
        tableName: tableName.value,
        direction: 'both',
        depth: BROWSE_FETCH_MAX_DEPTH
      }
      if (columnName.value.trim()) {
        params.columnName = columnName.value.trim()
      }
      const res = await api.get<BrowseResult>('/sqllineage/browse', { params })
      result.value = res
    } catch (err: unknown) {
      error.value = err instanceof Error ? err.message : '分析失败'
      result.value = null
    } finally {
      loading.value = false
    }
  }

  /** 清除表/列聚焦，回到全局图谱 */
  function clearTableFocus() {
    tableName.value = ''
    columnName.value = ''
    schemaName.value = ''
    result.value = null
    error.value = null
  }

  function reset() {
    tableName.value = ''
    columnName.value = ''
    schemaName.value = ''
    direction.value = 'both'
    depth.value = 10
    edgeTypeFilter.value = []
    showGlobalIsolatedNodes.value = false
    globalAnchorTable.value = ''
    result.value = null
    globalGraph.value = null
    error.value = null
    globalError.value = null
  }

  return {
    tableName, columnName, datasourceId, schemaName, direction, depth, edgeTypeFilter,
    showGlobalIsolatedNodes, globalAnchorTable,
    loading, globalLoading, result, globalGraph, error, globalError,
    upstreamCount, downstreamCount, columnRelations, hasTableFocus,
    directUpstream, indirectUpstream, totalUpstream,
    directDownstream, indirectDownstream, totalDownstream,
    fetchLineage, fetchGlobalGraph, clearTableFocus, reset
  }
})
