<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    title="全局搜索"
    width="560px"
    top="10vh"
    :close-on-click-modal="true"
    @opened="handleOpened"
    @closed="handleClosed"
  >
    <div class="search-body">
      <el-input
        ref="inputRef"
        v-model="query"
        placeholder="搜索表名、SQL、字段..."
        clearable
        size="large"
        @input="handleInput"
        @keydown.up.prevent="navigate(-1)"
        @keydown.down.prevent="navigate(1)"
        @keydown.enter.prevent="handleEnter"
        @keydown.esc="handleEsc"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>

      <!-- 搜索历史 -->
      <div v-if="!query && history.length > 0" class="search-history">
        <div class="history-header">
          <span class="history-title">搜索历史</span>
          <el-button text size="small" @click="clearHistory">清除</el-button>
        </div>
        <div class="history-list">
          <el-tag
            v-for="(item, idx) in history"
            :key="idx"
            size="small"
            effect="plain"
            closable
            @click="query = item; handleInput(item)"
            @close="removeHistory(idx)"
          >{{ item }}</el-tag>
        </div>
      </div>

      <!-- 加载中 -->
      <div v-if="loading" class="search-loading">
        <el-skeleton :rows="3" animated />
      </div>

      <!-- 搜索结果 -->
      <div v-else-if="results" class="search-results">
        <div v-if="results.tables?.length > 0" class="result-group">
          <div class="result-group-title">表 ({{ results.tables.length }})</div>
          <div
            v-for="(item, idx) in results.tables"
            :key="'t-' + item.id"
            class="result-item"
            :class="{ active: selectedIndex === flatIndex('table', idx) }"
            @click="selectResult('table', idx)"
          >
            <el-icon :size="16" color="#409eff"><Connection /></el-icon>
            <div class="result-content">
              <div class="result-name">{{ item.name }}</div>
              <div class="result-desc">{{ item.source }} · {{ item.columnCount }} 列</div>
            </div>
          </div>
        </div>

        <div v-if="results.browseItems?.length > 0" class="result-group">
          <div class="result-group-title">血缘浏览 ({{ results.browseItems.length }})</div>
          <div
            v-for="(item, idx) in results.browseItems"
            :key="'b-' + item.tableName"
            class="result-item"
            :class="{ active: selectedIndex === flatIndex('browse', idx) }"
            @click="selectResult('browse', idx)"
          >
            <el-icon :size="16" color="#e6a23c"><Share /></el-icon>
            <div class="result-content">
              <div class="result-name">{{ item.name }}</div>
              <div class="result-desc">{{ item.source }} · 打开血缘浏览</div>
            </div>
          </div>
        </div>

        <div v-if="results.analyses?.length > 0" class="result-group">
          <div class="result-group-title">分析记录 ({{ results.analyses.length }})</div>
          <div
            v-for="(item, idx) in results.analyses"
            :key="'a-' + item.id"
            class="result-item"
            :class="{ active: selectedIndex === flatIndex('analysis', idx) }"
            @click="selectResult('analysis', idx)"
          >
            <el-icon :size="16" color="#67c23a"><DataAnalysis /></el-icon>
            <div class="result-content">
              <div class="result-name">{{ item.sql?.substring(0, 80) }}{{ item.sql?.length > 80 ? '...' : '' }}</div>
              <div class="result-desc">{{ item.tableCount }} 张表 · {{ formatTime(item.createdAt) }}</div>
            </div>
          </div>
        </div>

        <el-empty v-if="results.total === 0" description="未找到相关结果" :image-size="80" />
      </div>
    </div>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Connection, DataAnalysis, Share } from '@element-plus/icons-vue'
import { search } from '../../api/search'
import { debounce } from 'lodash-es'
import { formatTime } from '../../shared/utils'

const props = defineProps({
  visible: { type: Boolean, default: false }
})

const emit = defineEmits(['update:visible'])

const router = useRouter()
const inputRef = ref(null)
const query = ref('')
const loading = ref(false)
const results = ref(null)
const selectedIndex = ref(-1)
const history = ref(JSON.parse(localStorage.getItem('search_history') || '[]'))

function saveHistory() {
  localStorage.setItem('search_history', JSON.stringify(history.value))
}

function addHistory(q) {
  if (!q || history.value.includes(q)) return
  history.value.unshift(q)
  if (history.value.length > 10) history.value = history.value.slice(0, 10)
  saveHistory()
}

function removeHistory(idx) {
  history.value.splice(idx, 1)
  saveHistory()
}

function clearHistory() {
  history.value = []
  saveHistory()
}

const debouncedSearch = debounce(async (q) => {
  if (!q.trim()) {
    results.value = null
    selectedIndex.value = -1
    return
  }
  loading.value = true
  try {
    const res = await search({ q, type: 'all', page: 0, size: 10 })
    results.value = res || { tables: [], browseItems: [], analyses: [], total: 0 }
    selectedIndex.value = -1
  } catch {
    results.value = { tables: [], analyses: [], total: 0 }
  } finally {
    loading.value = false
  }
}, 300)

function handleInput(val) {
  debouncedSearch(val)
}

function flatIndex(type, idx) {
  const t = results.value?.tables?.length || 0
  const b = results.value?.browseItems?.length || 0
  if (type === 'table') return idx
  if (type === 'browse') return t + idx
  return t + b + idx
}

function totalItems() {
  if (!results.value) return 0
  return (results.value.tables?.length || 0)
    + (results.value.browseItems?.length || 0)
    + (results.value.analyses?.length || 0)
}

function navigate(dir) {
  const total = totalItems()
  if (total === 0) return
  selectedIndex.value = (selectedIndex.value + dir + total) % total
}

function handleEnter() {
  if (selectedIndex.value < 0 || !results.value) return
  const tLen = results.value.tables?.length || 0
  const bLen = results.value.browseItems?.length || 0
  addHistory(query.value)
  emit('update:visible', false)
  if (selectedIndex.value < tLen) {
    const item = results.value.tables[selectedIndex.value]
    router.push({ path: '/lineage', query: { search: item.name } })
  } else if (selectedIndex.value < tLen + bLen) {
    const item = results.value.browseItems[selectedIndex.value - tLen]
    router.push({ path: '/data-browser', query: { table: item.tableName, column: item.columnName || undefined } })
  } else {
    const item = results.value.analyses[selectedIndex.value - tLen - bLen]
    router.push({ path: `/lineage/${item.id}` })
  }
}

function selectResult(type, idx) {
  selectedIndex.value = flatIndex(type, idx)
  handleEnter()
}

function handleEsc() {
  emit('update:visible', false)
}

function handleOpened() {
  query.value = ''
  results.value = null
  selectedIndex.value = -1
  setTimeout(() => inputRef.value?.focus(), 100)
}

function handleClosed() {
  debouncedSearch.cancel()
}
</script>

<style scoped>
.search-body { min-height: 200px; }
.search-loading { margin-top: 16px; }
.search-history { margin-top: 12px; }
.history-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.history-title { font-size: 12px; color: var(--el-text-color-secondary, #606266); }
.history-list { display: flex; flex-wrap: wrap; gap: 6px; }
.search-results { margin-top: 12px; }
.result-group { margin-bottom: 16px; }
.result-group-title { font-size: 12px; font-weight: 600; color: var(--el-text-color-secondary, #606266); margin-bottom: 8px; text-transform: uppercase; letter-spacing: 0.5px; }
.result-item { display: flex; align-items: flex-start; gap: 10px; padding: 8px 12px; border-radius: 6px; cursor: pointer; transition: background 0.15s; }
.result-item:hover, .result-item.active { background: var(--el-color-primary-light-9, #ecf5ff); }
.result-content { flex: 1; min-width: 0; }
.result-name { font-size: 14px; color: var(--el-text-color-primary, #303133); line-height: 1.4; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.result-desc { font-size: 12px; color: var(--el-text-color-secondary, #606266); margin-top: 2px; }
</style>
