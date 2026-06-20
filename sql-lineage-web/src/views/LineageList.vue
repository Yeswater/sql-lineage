<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <span class="page-title"><strong>分析历史</strong></span>
        <el-button type="primary" @click="showUnifiedImport = true">
          <el-icon><Upload /></el-icon> 导入分析
        </el-button>
      </div>
      <div class="filter-row">
        <el-input v-model="filterKeyword" placeholder="搜索 SQL / 摘要" clearable style="width: 240px" @keyup.enter="handleSearch" />
        <el-input v-model="filterTaskId" placeholder="任务 ID" clearable style="width: 180px" @keyup.enter="handleSearch" />
        <el-select v-model="filterConfidence" placeholder="置信度" clearable style="width: 140px" @change="handleSearch">
          <el-option label="高置信" value="HIGH" />
          <el-option label="中置信" value="MEDIUM" />
          <el-option label="低置信" value="LOW" />
          <el-option label="冲突待审" value="CONFLICT" />
        </el-select>
        <el-button type="primary" @click="handleSearch">筛选</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </div>
    </template>

    <TableScrollWrap v-slot="{ tableHeight }">
      <el-table :data="analyses" v-loading="loading" stripe style="width: 100%" :height="tableHeight">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="SQL 预览" min-width="220">
          <template #default="{ row }">
            <SqlPreviewCell :sql="row.originalSql" :max-len="48" />
          </template>
        </el-table-column>
        <el-table-column prop="sqlType" label="类型" width="80" />
        <el-table-column prop="confidence" label="置信度" width="100">
          <template #default="{ row }">
            <el-tag v-if="row.confidence" size="small" :type="confidenceTagType(row.confidence)">
              {{ confidenceLabel(row.confidence) }}
            </el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="taskId" label="任务 ID" width="120" show-overflow-tooltip />
        <el-table-column prop="summary" label="摘要" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="$router.push(`/lineage/${row.id}`)">查看</el-button>
            <el-popconfirm title="确认删除此分析记录？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button size="small" type="danger" link>删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <template #footer>
      <AppPagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :total="total"
        @change="fetchData"
      />
      <el-empty v-if="!total && !loading" description="暂无分析记录，点击「导入分析」开始" />
    </template>

    <UnifiedImportDialog
      v-model:visible="showUnifiedImport"
      @success="fetchData"
      @open-json="showJsonImportDialog = true"
    />
    <JsonImportDialog v-model:visible="showJsonImportDialog" @imported="fetchData" />
  </PageShell>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { Upload } from '@element-plus/icons-vue'
import { listAnalyses, deleteAnalysis } from '../api/lineage'
import { ElMessage } from 'element-plus'
import JsonImportDialog from '../components/json/JsonImportDialog.vue'
import UnifiedImportDialog from '../components/list/UnifiedImportDialog.vue'
import SqlPreviewCell from '../components/common/SqlPreviewCell.vue'
import AppPagination from '../components/common/AppPagination.vue'
import PageShell from '../components/layout/PageShell.vue'
import TableScrollWrap from '../components/layout/TableScrollWrap.vue'
import { formatTime, confidenceLabel, relationTagType as confidenceTagType } from '../shared/utils'
import { DEFAULT_PAGE_SIZE } from '../shared/pagination'
import { useNotificationStore } from '../stores/notificationStore'

const route = useRoute()
const router = useRouter()
const notificationStore = useNotificationStore()
const { importProgressMap, flowNodeUpdateSeq } = storeToRefs(notificationStore)

const loading = ref(true)
let loadingTimeout = null
let listRefreshTimer = null

const analyses = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const filterKeyword = ref('')
const filterTaskId = ref('')
const filterConfidence = ref('')
const filterToday = ref(false)
const showUnifiedImport = ref(false)
const showJsonImportDialog = ref(false)

watch(() => route.query, (q) => {
  if (q.taskId) filterTaskId.value = String(q.taskId)
  if (q.search) filterKeyword.value = String(q.search)
  if (q.action === 'import') showUnifiedImport.value = true
  filterToday.value = q.today === '1' || q.today === 'true'
}, { immediate: true })

function handleSearch() {
  currentPage.value = 1
  fetchData()
}

function resetFilters() {
  filterKeyword.value = ''
  filterTaskId.value = ''
  filterConfidence.value = ''
  filterToday.value = false
  router.replace({ path: '/lineage', query: {} })
  handleSearch()
}

async function fetchData() {
  loading.value = true
  if (loadingTimeout) clearTimeout(loadingTimeout)
  loadingTimeout = setTimeout(() => {
    loading.value = false
    ElMessage.warning('请求超时，请检查后端服务是否正常运行')
  }, 15000)
  try {
    const res = await listAnalyses(currentPage.value, pageSize.value, {
      keyword: filterKeyword.value.trim(),
      taskId: filterTaskId.value.trim(),
      confidence: filterConfidence.value,
      today: filterToday.value ? '1' : ''
    })
    analyses.value = res?.records || []
    total.value = res?.total || 0
  } catch {
    analyses.value = []
    total.value = 0
  } finally {
    clearTimeout(loadingTimeout)
    loadingTimeout = null
    loading.value = false
  }
}

async function handleDelete(id) {
  try {
    await deleteAnalysis(id)
    ElMessage.success('已删除')
    fetchData()
  } catch {
    /* 拦截器处理 */
  }
}

/** 防抖刷新，避免 WebSocket 高频推送导致重复请求 */
function scheduleListRefresh() {
  if (listRefreshTimer) clearTimeout(listRefreshTimer)
  listRefreshTimer = setTimeout(() => {
    listRefreshTimer = null
    fetchData()
  }, 800)
}

const TERMINAL_TASK_STATUS = new Set(['COMPLETED', 'FAILED', 'COMPLETED_WITH_ERRORS'])

watch(importProgressMap, (map) => {
  const hasTerminal = Object.values(map).some(
    p => p?.taskStatus && TERMINAL_TASK_STATUS.has(p.taskStatus)
  )
  if (hasTerminal) scheduleListRefresh()
}, { deep: true })

watch(flowNodeUpdateSeq, () => scheduleListRefresh())

onMounted(() => {
  notificationStore.connectWebSocket()
  fetchData()
})
onBeforeUnmount(() => {
  if (loadingTimeout) clearTimeout(loadingTimeout)
  if (listRefreshTimer) clearTimeout(listRefreshTimer)
})
</script>

<style scoped>
.header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.page-title {
  font-size: 16px;
}

.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
}
</style>
