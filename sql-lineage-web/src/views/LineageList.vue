<template>
  <PageShell layout="table">
    <template #header>
      <PageHeader title="血缘分析">
      <template #actions>
        <el-button type="primary" @click="showUnifiedImport = true">
          <el-icon><Upload /></el-icon> 导入分析
        </el-button>
        <el-button @click="compareDialogRef?.open()">分析对比</el-button>
      </template>
    </PageHeader>

    <FilterBar collapsible :active-count="activeFilterCount">
      <el-input
        v-model="filterKeyword"
        placeholder="搜索 SQL / 摘要"
        clearable
        style="width: 220px"
        @keyup.enter="handleSearch"
      />
      <el-input
        v-model="filterTaskId"
        placeholder="任务 ID"
        clearable
        style="width: 160px"
        @keyup.enter="handleSearch"
      />
      <el-select
        v-model="filterConfidence"
        placeholder="置信度"
        clearable
        style="width: 140px"
        @change="handleSearch"
      >
        <el-option
          v-for="opt in CONFIDENCE_FILTER_OPTIONS"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <el-select
        v-model="filterParseSource"
        placeholder="解析来源"
        clearable
        style="width: 120px"
        @change="handleSearch"
      >
        <el-option
          v-for="opt in PARSE_SOURCE_FILTER_OPTIONS"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <el-select
        v-model="filterSqlType"
        placeholder="SQL 类型"
        clearable
        style="width: 110px"
        @change="handleSearch"
      >
        <el-option
          v-for="opt in SQL_TYPE_FILTER_OPTIONS"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <el-select
        v-model="filterFixAction"
        placeholder="审核状态"
        clearable
        style="width: 120px"
        @change="handleSearch"
      >
        <el-option
          v-for="opt in AUDIT_STATUS_FILTER_OPTIONS"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
      <template #actions>
        <el-button type="primary" @click="handleSearch">筛选</el-button>
        <el-button @click="resetFilters">重置</el-button>
      </template>
      </FilterBar>
    </template>

    <PageCard class="page-card__body" :class="tableWidthClass">
      <TableScrollWrap v-slot="{ tableHeight }">
        <el-table
          :key="tableBehaviorVersion"
          :data="analyses"
          v-loading="loading"
          stripe
          size="small"
          :style="tableStyle"
          :height="resolveTableHeight(tableHeight)"
          :default-sort="{ prop: 'createdAt', order: 'descending' }"
          @header-dragend="onHeaderDragEnd"
        >
          <el-table-column v-if="colVisible('index')" label="序号" :width="colWidth('index', 60)">
            <template #default="{ $index }">{{ rowIndex($index) }}</template>
          </el-table-column>
          <el-table-column v-if="colVisible('sqlType')" prop="sqlType" label="类型" :width="colWidth('sqlType', 76)" />
          <el-table-column v-if="colVisible('confidence')" prop="confidence" label="置信度" :width="colWidth('confidence', 96)">
            <template #default="{ row }">
              <el-tag v-if="row.confidence" size="small" :type="confidenceTagType(row.confidence)">
                {{ confidenceLabel(row.confidence) }}
              </el-tag>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column v-if="colVisible('parseSource')" prop="parseSource" label="解析来源" :width="colWidth('parseSource', 90)">
            <template #default="{ row }">{{ parseSourceLabel(row.parseSource) }}</template>
          </el-table-column>
          <el-table-column v-if="colVisible('conflict')" label="冲突信息" :width="colWidth('conflict', 120)" show-overflow-tooltip>
            <template #default="{ row }">{{ formatConflictInfo(row) }}</template>
          </el-table-column>
          <el-table-column v-if="colVisible('auditStatus')" label="审核状态" :width="colWidth('auditStatus', 88)">
            <template #default="{ row }">
              <el-tag size="small" :type="auditStatusTagType(row)">
                {{ auditStatusLabel(row) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="colVisible('taskId')" prop="taskId" label="任务 ID" :width="colWidth('taskId', 150)" show-overflow-tooltip />
          <el-table-column v-if="colVisible('summary')" prop="summary" label="摘要" :min-width="colWidth('summary', 220)" show-overflow-tooltip :resizable="false" />
          <el-table-column v-if="colVisible('createdAt')" prop="createdAt" label="时间" :width="colWidth('createdAt', 160)" sortable="custom">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column v-if="colVisible('actions')" label="操作" :width="actionsColumnWidth" fixed="right" :resizable="false">
            <template #default="{ row }">
              <el-button
                text
                size="small"
                :disabled="row.reviewRequired"
                @click="goDetail(row.id)"
              >
                查看
              </el-button>
              <el-button
                text
                size="small"
                type="warning"
                :disabled="!canAudit(row)"
                @click="goAudit(row.id)"
              >
                审核
              </el-button>
              <el-button
                text
                size="small"
                type="danger"
                @click="handleDelete(row.id)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </TableScrollWrap>
    </PageCard>

    <template #footer>
      <AppPagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :total="total"
        @change="fetchData"
      />
      <AppEmpty
        v-if="!total && !loading"
        description="暂无分析记录，点击「导入分析」开始"
      />
    </template>

    <UnifiedImportDialog
      v-model:visible="showUnifiedImport"
      @success="fetchData"
      @open-json="showJsonImportDialog = true"
    />
    <JsonImportDialog v-model:visible="showJsonImportDialog" @imported="fetchData" />
    <LineageCompareDialog ref="compareDialogRef" />
  </PageShell>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { Upload } from '@element-plus/icons-vue'
import { listAnalyses, deleteAnalysis } from '../api/lineage'
import { ElMessage, ElMessageBox } from 'element-plus'
import JsonImportDialog from '../components/json/JsonImportDialog.vue'
import UnifiedImportDialog from '../components/list/UnifiedImportDialog.vue'
import LineageCompareDialog from '../components/lineage/LineageCompareDialog.vue'
import AppPagination from '../components/common/AppPagination.vue'
import AppEmpty from '../components/common/AppEmpty.vue'
import PageShell from '../components/layout/PageShell.vue'
import PageHeader from '../components/layout/PageHeader.vue'
import PageCard from '../components/layout/PageCard.vue'
import FilterBar from '../components/layout/FilterBar.vue'
import TableScrollWrap from '../components/layout/TableScrollWrap.vue'
import {
  formatTime,
  confidenceLabel,
  parseSourceLabel,
  auditStatusLabel,
  auditStatusTagType,
  resolveAuditStatus,
  relationTagType as confidenceTagType
} from '../shared/utils'
import {
  CONFIDENCE_FILTER_OPTIONS,
  PARSE_SOURCE_FILTER_OPTIONS,
  SQL_TYPE_FILTER_OPTIONS,
  AUDIT_STATUS_FILTER_OPTIONS
} from '../shared/constants'
import { DEFAULT_PAGE_SIZE } from '../shared/pagination'
import { COL, COL_MIN } from '../shared/tableColumns'
import { useNotificationStore } from '../stores/notificationStore'
import { useAnalysisStore } from '../stores/analysisStore'
import { getTablePageBehavior, TablePageKey } from '../shared/tableBehavior'

const route = useRoute()
const router = useRouter()
const notificationStore = useNotificationStore()
const analysisStore = useAnalysisStore()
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
const filterParseSource = ref('')
const filterSqlType = ref('')
const filterFixAction = ref('')
const filterToday = ref(false)
const showUnifiedImport = ref(false)
const compareDialogRef = ref(null)
const showJsonImportDialog = ref(false)
/** 表格行为版本号：每次配置变更后自增，强制 el-table 重渲染 */
const tableBehaviorVersion = ref(0)

const lineageTableBehavior = computed(() =>
  getTablePageBehavior(analysisStore.tableBehaviorConfig, TablePageKey.LINEAGE)
)

const actionsColumnWidth = computed(() => {
  const col = lineageTableBehavior.value.columns.find((c) => c.key === 'actions')
  return col?.width || 200
})

const tableWidthClass = computed(() => {
  const mode = lineageTableBehavior.value.tableWidthMode
  if (mode === 'content') {
    return 'page-card--table-content-fit'
  }
  return ''
})

const tableStyle = computed(() => {
  const behavior = lineageTableBehavior.value
  if (behavior.tableWidthMode === 'fixed' && behavior.tableWidth) {
    return { width: `${behavior.tableWidth}px` }
  }
  if (behavior.tableWidthMode === 'content') {
    return { width: 'auto', maxWidth: '100%' }
  }
  return { width: '100%' }
})

/** 按系统配置解析表格高度 */
function resolveTableHeight(measured) {
  const behavior = lineageTableBehavior.value
  if (behavior.tableHeightMode === 'fixed' && behavior.tableHeight) {
    return behavior.tableHeight
  }
  return measured
}

/** 从配置读取列宽（px / min-width） */
function colWidth(key, fallbackPx) {
  const col = lineageTableBehavior.value.columns.find((c) => c.key === key)
  if (!col) return fallbackPx
  if (!col.visible) return 0
  return col.width || fallbackPx
}

/** 列是否在配置中可见 */
function colVisible(key) {
  const col = lineageTableBehavior.value.columns.find((c) => c.key === key)
  return col ? col.visible : true
}

/** 表格列拖动结束后持久化宽度 */
function onHeaderDragEnd(newWidth, _oldWidth, column) {
  if (!column?.property && !column?.id) return
  const colKey = column.property || column.id
  const config = lineageTableBehavior.value
  const colCfg = config.columns.find((c) => c.key === colKey)
  if (colCfg && newWidth > 0) {
    colCfg.width = newWidth
    syncTableBehaviorToServer()
  }
}

/** 防抖持久化表格行为配置 */
let behaviorSaveTimer = null
function syncTableBehaviorToServer() {
  if (behaviorSaveTimer) clearTimeout(behaviorSaveTimer)
  behaviorSaveTimer = setTimeout(() => {
    analysisStore.saveTableBehaviorConfig()
  }, 2000)
}

/** 表格行为版本号监听：config 变更后自增 */
watch(
  () => analysisStore.tableBehaviorConfig,
  () => { tableBehaviorVersion.value++ },
  { deep: true }
)

watch(() => route.query, (q) => {
  if (q.taskId) filterTaskId.value = String(q.taskId)
  if (q.search) filterKeyword.value = String(q.search)
  if (q.action === 'import') showUnifiedImport.value = true
  filterToday.value = q.today === '1' || q.today === 'true'
}, { immediate: true })

function rowIndex(index) {
  return (currentPage.value - 1) * pageSize.value + index + 1
}

function formatConflictInfo(row) {
  if (row.conflictCount > 0) return `${row.conflictCount}处冲突`
  if (row.confidence === 'CONFLICT') return row.conflictSummary || '暂无冲突明细'
  if (row.fixAction === 'APPLIED' || row.fixAction === 'REJECTED') return '已处理冲突'
  return '-'
}

function canAudit(row) {
  return row.confidence === 'CONFLICT' && resolveAuditStatus(row) === 'PENDING'
}

/** 已激活筛选项数量（折叠态角标） */
const activeFilterCount = computed(() => {
  let n = 0
  if (filterKeyword.value) n++
  if (filterTaskId.value) n++
  if (filterConfidence.value) n++
  if (filterParseSource.value) n++
  if (filterSqlType.value) n++
  if (filterFixAction.value) n++
  if (filterToday.value) n++
  return n
})

function goDetail(id) {
  router.push(`/lineage/${id}`)
}

function goAudit(id) {
  router.push(`/lineage/${id}`)
}

function handleSearch() {
  currentPage.value = 1
  fetchData()
}

function resetFilters() {
  filterKeyword.value = ''
  filterTaskId.value = ''
  filterConfidence.value = ''
  filterParseSource.value = ''
  filterSqlType.value = ''
  filterFixAction.value = ''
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
      parseSource: filterParseSource.value,
      sqlType: filterSqlType.value,
      fixAction: filterFixAction.value,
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
    await ElMessageBox.confirm('确认删除此分析记录？', '提示', { type: 'warning' })
    await deleteAnalysis(id)
    ElMessage.success('已删除')
    fetchData()
  } catch {
    /* 取消或拦截器处理 */
  }
}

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

