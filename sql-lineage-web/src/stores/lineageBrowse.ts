import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import api from '../api/request'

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

/**
 * 血缘浏览状态管理 Store
 */
export const useLineageBrowseStore = defineStore('lineageBrowse', () => {
  const tableName = ref('')
  const columnName = ref('')
  const datasourceId = ref<number | null>(null)
  const schemaName = ref('')
  const direction = ref('both')
  const depth = ref(10)
  const loading = ref(false)
  const result = ref<BrowseResult | null>(null)
  const error = ref<string | null>(null)

  const upstreamCount = computed(() => result.value?.upstream?.length ?? 0)
  const downstreamCount = computed(() => result.value?.downstream?.length ?? 0)
  const directUpstream = computed(() => result.value?.upstream?.filter(t => t.depth === 1).length ?? 0)
  const indirectUpstream = computed(() => upstreamCount.value - directUpstream.value)
  const totalUpstream = computed(() => upstreamCount.value)
  const directDownstream = computed(() => result.value?.downstream?.filter(t => t.depth === 1).length ?? 0)
  const indirectDownstream = computed(() => downstreamCount.value - directDownstream.value)
  const totalDownstream = computed(() => downstreamCount.value)

  const columnRelations = computed(() => result.value?.columnRelations ?? [])

  async function fetchLineage() {
    if (!datasourceId.value) {
      error.value = '请先选择数据源'
      return
    }
    if (!tableName.value) {
      error.value = '请选择或输入表名'
      return
    }
    loading.value = true
    error.value = null
    try {
      const params: Record<string, string | number> = {
        tableName: tableName.value,
        direction: direction.value,
        depth: depth.value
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

  function reset() {
    tableName.value = ''
    columnName.value = ''
    direction.value = 'both'
    depth.value = 10
    result.value = null
    error.value = null
  }

  return {
    tableName, columnName, datasourceId, schemaName, direction, depth, loading, result, error,
    upstreamCount, downstreamCount, columnRelations,
    directUpstream, indirectUpstream, totalUpstream,
    directDownstream, indirectDownstream, totalDownstream,
    fetchLineage, reset
  }
})
