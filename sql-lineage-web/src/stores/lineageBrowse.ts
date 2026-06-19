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
}

/**
 * 血缘浏览状态管理 Store
 */
export const useLineageBrowseStore = defineStore('lineageBrowse', () => {
  const tableName = ref('')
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

  async function fetchLineage() {
    if (!tableName.value) {
      error.value = '请输入表名'
      return
    }
    loading.value = true
    error.value = null
    try {
      const res = await api.get<BrowseResult>('/sqllineage/browse', {
        params: { tableName: tableName.value, direction: direction.value, depth: depth.value }
      })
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
    direction.value = 'both'
    depth.value = 10
    result.value = null
    error.value = null
  }

  return {
    tableName, direction, depth, loading, result, error,
    upstreamCount, downstreamCount,
    directUpstream, indirectUpstream, totalUpstream,
    directDownstream, indirectDownstream, totalDownstream,
    fetchLineage, reset
  }
})
