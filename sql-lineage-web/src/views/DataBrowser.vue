<template>
  <PageShell layout="fill" class="data-browser-shell">
    <div class="browser-layout">
      <!-- 左侧：Navicat 风格元数据树 -->
      <aside class="metadata-sidebar">
        <div class="sidebar-header">
          <label class="field-label">数据源</label>
          <el-select
            v-model="store.datasourceId"
            placeholder="请选择"
            size="small"
            style="width: 100%; margin-bottom: 8px"
            @change="onDatasourceChange"
          >
            <el-option v-for="ds in datasources" :key="ds.id" :label="ds.name" :value="ds.id" />
          </el-select>
          <div class="sidebar-actions">
            <el-button size="small" @click="drawerVisible = true">管理</el-button>
            <el-button size="small" type="primary" :loading="syncingCurrent" :disabled="!store.datasourceId" @click="syncCurrentDatasource">
              同步
            </el-button>
          </div>
        </div>
        <MetadataObjectTree
          ref="metadataTreeRef"
          :datasource-id="store.datasourceId"
          :requires-schema="requiresSchema"
          @select="onTreeSelect"
        />
      </aside>

      <!-- 右侧：查询与结果 -->
      <main class="browser-main">
        <el-card shadow="never" class="query-card">
          <div class="query-row">
            <div class="query-field selection-display">
              <label class="field-label">当前对象</label>
              <span v-if="store.tableName" class="object-path">{{ displayObjectPath }}</span>
              <span v-else class="object-placeholder">{{ selectionHint }}</span>
            </div>
            <el-button type="primary" :loading="store.loading" :disabled="!store.tableName" @click="handleAnalyze">
              {{ store.loading ? '分析中...' : '开始分析' }}
            </el-button>
            <el-button
              :disabled="!store.result || exporting"
              :loading="exporting"
              @click="handleExport"
            >
              导出
            </el-button>
          </div>

          <div class="query-row query-options">
            <div class="query-field">
              <label class="field-label">视图模式</label>
              <el-radio-group v-model="store.direction">
                <el-radio-button value="both">双向</el-radio-button>
                <el-radio-button value="upstream">仅上游</el-radio-button>
                <el-radio-button value="downstream">仅下游</el-radio-button>
              </el-radio-group>
            </div>
            <div class="query-field">
              <label class="field-label">深度</label>
              <el-input-number v-model="store.depth" :min="1" :max="20" size="small" style="width: 120px" />
            </div>
          </div>
        </el-card>

        <div v-if="store.loading && !store.result" class="loading-state">
          <el-skeleton :rows="5" animated />
        </div>

        <el-alert
          v-else-if="store.error"
          :title="store.error"
          type="error"
          show-icon
          style="margin-top: 16px"
        >
          <template #action>
            <el-button size="small" type="danger" @click="handleAnalyze">重试</el-button>
          </template>
        </el-alert>

        <el-empty
          v-else-if="!store.result"
          description="请从左侧元数据树选择表，点击分析查看上下游血缘"
          class="result-empty"
        />

        <div
          v-else
          v-loading="store.loading"
          class="result-panel"
        >
          <el-tabs v-model="resultTab" class="result-tabs" @tab-change="onResultTabChange">
            <el-tab-pane label="表级图谱" name="table-graph" class="graph-tab-pane">
              <LineageGraphG6
                ref="tableGraphRef"
                layout-mode="browse"
                fill
                :render-key="graphRenderKey"
                :center-table="store.tableName"
                :direction="store.direction"
                :max-depth="store.depth"
                :upstream="store.result?.upstream || []"
                :downstream="store.result?.downstream || []"
                :table-edges="store.result?.tableEdges || []"
              />
            </el-tab-pane>
            <el-tab-pane label="字段级图谱" name="column-graph" :disabled="!hasColumnGraph" class="graph-tab-pane">
              <LineageGraphG6
                v-if="hasColumnGraph"
                ref="columnGraphRef"
                layout-mode="column"
                fill
                :render-key="graphRenderKey"
                :center-table="store.tableName"
                :center-column="store.columnName"
                :direction="store.direction"
                :max-depth="store.depth"
                :column-relations="store.columnRelations"
              />
              <el-empty v-else description="请从左侧树选择列后再分析" />
            </el-tab-pane>
            <el-tab-pane label="上下游列表" name="list" class="list-tab-pane">
              <div class="stat-cards">
                <div class="stat-group">
                  <div class="stat-group-label">上游</div>
                  <div class="stat-card">
                    <div class="stat-value">{{ filteredStatUpstream.direct }}</div>
                    <div class="stat-label">直接上游</div>
                  </div>
                  <div class="stat-card">
                    <div class="stat-value">{{ filteredStatUpstream.indirect }}</div>
                    <div class="stat-label">间接上游</div>
                  </div>
                  <div class="stat-card accent">
                    <div class="stat-value">{{ filteredStatUpstream.total }}</div>
                    <div class="stat-label">共计上游</div>
                  </div>
                </div>
                <div class="stat-group">
                  <div class="stat-group-label">下游</div>
                  <div class="stat-card">
                    <div class="stat-value">{{ filteredStatDownstream.direct }}</div>
                    <div class="stat-label">直接下游</div>
                  </div>
                  <div class="stat-card">
                    <div class="stat-value">{{ filteredStatDownstream.indirect }}</div>
                    <div class="stat-label">间接下游</div>
                  </div>
                  <div class="stat-card accent">
                    <div class="stat-value">{{ filteredStatDownstream.total }}</div>
                    <div class="stat-label">共计下游</div>
                  </div>
                </div>
              </div>

              <el-card v-if="filteredColumnRelations.length" shadow="never" class="column-relations-card">
                <template #header><strong>列级直接关系（{{ store.tableName }}.{{ store.columnName }}）</strong></template>
                <el-table :data="filteredColumnRelations" stripe size="small">
                  <el-table-column prop="sourceTable" label="源表" min-width="140" />
                  <el-table-column prop="sourceColumn" label="源列" width="120" />
                  <el-table-column prop="targetTable" label="目标表" min-width="140" />
                  <el-table-column prop="targetColumn" label="目标列" width="120" />
                  <el-table-column prop="relationType" label="关系类型" width="100" />
                </el-table>
              </el-card>

              <el-card shadow="never" class="result-table-card">
                <el-table :data="filteredResults" stripe style="width: 100%" @sort-change="handleSortChange">
                  <el-table-column label="方向" width="100" prop="directionText" sortable="custom">
                    <template #default="{ row }">
                      <span :class="row.direction === 'upstream' ? 'dir-up' : 'dir-down'">
                        {{ row.directionText }}
                      </span>
                    </template>
                  </el-table-column>
                  <el-table-column label="表名" prop="tableName" min-width="200" sortable="custom" />
                  <el-table-column label="距离" width="80" prop="depth" sortable="custom" />
                  <el-table-column label="关系类型" width="140" prop="relationType" sortable="custom" />
                  <el-table-column label="操作" width="100" fixed="right">
                    <template #default="{ row }">
                      <el-button text size="small" @click="goToDetail(row.tableName)">详情</el-button>
                    </template>
                  </el-table-column>
                </el-table>
              </el-card>
            </el-tab-pane>
          </el-tabs>
        </div>
      </main>
    </div>

    <DatasourceManageDrawer
      v-model:visible="drawerVisible"
      @changed="onDatasourceListChanged"
      @synced="onDatasourceSynced"
    />
  </PageShell>
</template>

<script setup>
import { computed, ref, onMounted, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageShell from '../components/layout/PageShell.vue'
import { useLineageBrowseStore } from '../stores/lineageBrowse'
import { listDatasources, syncDatasourceMetadata } from '../api/datasource'
import MetadataObjectTree from '../components/metadata/MetadataObjectTree.vue'
import DatasourceManageDrawer from '../components/datasource/DatasourceManageDrawer.vue'
import LineageGraphG6 from '../components/lineage/LineageGraphG6.vue'
import { formatBrowseObjectPath } from '../shared/lineageGraphAdapter'
import {
  buildBrowseListRows,
  filterColumnRelationsByDirection
} from '../shared/browseLineageFilters'
import { exportBrowseLineageWorkbook } from '../shared/browseLineageExport'

const router = useRouter()
const route = useRoute()
const store = useLineageBrowseStore()
const sortKey = ref('')
const sortOrder = ref('')
const datasources = ref([])
const metadataTreeRef = ref(null)
const drawerVisible = ref(false)
const syncingCurrent = ref(false)
const resultTab = ref('table-graph')
const graphRenderKey = ref(0)
const exporting = ref(false)
const tableGraphRef = ref(null)
const columnGraphRef = ref(null)

const displayObjectPath = computed(() =>
  formatBrowseObjectPath(store.schemaName, store.tableName, store.columnName)
)

const hasColumnGraph = computed(() =>
  !!store.columnName && (store.columnRelations?.length || 0) > 0
)

const selectedDatasource = computed(() =>
  datasources.value.find((ds) => ds.id === store.datasourceId) || null
)

const requiresSchema = computed(() => {
  const type = (selectedDatasource.value?.type || '').toLowerCase()
  return type.includes('postgres') || type.includes('clickhouse')
})

const selectionHint = computed(() => {
  if (!store.datasourceId) return '请先选择数据源'
  return '请从左侧树选择表'
})

const filteredColumnRelations = computed(() =>
  filterColumnRelationsByDirection(
    store.columnRelations,
    store.tableName,
    store.columnName,
    store.direction
  )
)

const exportListRows = computed(() =>
  buildBrowseListRows(
    store.result?.upstream || [],
    store.result?.downstream || [],
    store.direction,
    store.depth
  )
)

const filteredStatUpstream = computed(() => {
  const rows = exportListRows.value.filter(row => row.direction === 'upstream')
  return {
    direct: rows.filter(row => row.depth === 1).length,
    indirect: rows.filter(row => row.depth > 1).length,
    total: rows.length
  }
})

const filteredStatDownstream = computed(() => {
  const rows = exportListRows.value.filter(row => row.direction === 'downstream')
  return {
    direct: rows.filter(row => row.depth === 1).length,
    indirect: rows.filter(row => row.depth > 1).length,
    total: rows.length
  }
})

const filteredResults = computed(() => {
  let all = exportListRows.value.map(row => ({ ...row }))

  if (sortKey.value) {
    all.sort((a, b) => {
      const va = a[sortKey.value]
      const vb = b[sortKey.value]
      if (typeof va === 'string') return sortOrder.value === 'ascending' ? va.localeCompare(vb) : vb.localeCompare(va)
      return sortOrder.value === 'ascending' ? (va - vb) : (vb - va)
    })
  }

  return all
})

async function loadDatasources() {
  try {
    datasources.value = await listDatasources() || []
  } catch {
    datasources.value = []
  }
}

function onDatasourceChange() {
  store.schemaName = ''
  store.tableName = ''
  store.columnName = ''
  store.result = null
  store.error = null
}

/** 元数据树点选表/列 */
function onTreeSelect({ schema, table, column }) {
  store.schemaName = schema || ''
  store.tableName = table || ''
  store.columnName = column || ''
}

async function syncCurrentDatasource() {
  if (!store.datasourceId) return
  syncingCurrent.value = true
  try {
    const result = await syncDatasourceMetadata(store.datasourceId)
    ElMessage.success(`同步完成：新增/更新 ${result.syncedTables} 表`)
    metadataTreeRef.value?.refresh()
  } catch (e) {
    ElMessage.error(e?.message || '同步失败')
  } finally {
    syncingCurrent.value = false
  }
}

async function onDatasourceListChanged() {
  await loadDatasources()
  metadataTreeRef.value?.refresh()
}

function onDatasourceSynced() {
  metadataTreeRef.value?.refresh()
}

watch(() => route.query.manage, (v) => {
  if (v === 'datasource') drawerVisible.value = true
}, { immediate: true })

watch(() => route.query, (q) => {
  if (q.table) store.tableName = String(q.table)
  if (q.column) store.columnName = String(q.column)
  if (q.table && !store.result) store.fetchLineage()
}, { immediate: true })

/** 视图模式 / 深度变更后自动重新分析并刷新图谱 */
watch(
  [() => store.direction, () => store.depth],
  () => {
    if (!store.tableName || !store.result || store.loading) return
    store.fetchLineage().then(() => {
      graphRenderKey.value += 1
    })
  }
)

onMounted(loadDatasources)

function handleAnalyze() {
  store.fetchLineage().then(() => {
    graphRenderKey.value += 1
    if (hasColumnGraph.value) {
      resultTab.value = 'column-graph'
    } else {
      resultTab.value = 'table-graph'
    }
  })
}

/** 切换 Tab 后重新渲染图谱（避免隐藏 Tab 内画布尺寸为 0） */
function onResultTabChange(tabName) {
  nextTick(() => {
    graphRenderKey.value += 1
    const refMap = {
      'table-graph': tableGraphRef,
      'column-graph': columnGraphRef
    }
    refMap[tabName]?.value?.renderGraph?.()
  })
}

function handleSortChange({ prop, order }) {
  sortKey.value = prop || ''
  sortOrder.value = order || ''
}

function goToDetail(tableName) {
  router.push({ path: '/lineage', query: { search: tableName } })
}

/** 导出当前图谱 PNG + 上下游列表（Excel） */
async function handleExport() {
  if (!store.result) {
    ElMessage.warning('请先完成血缘分析')
    return
  }
  exporting.value = true
  try {
    const graphRef = resultTab.value === 'column-graph' ? columnGraphRef.value : tableGraphRef.value
    const pngBlob = graphRef?.exportAsImageBlob
      ? await graphRef.exportAsImageBlob()
      : null
    const graphTabLabel = resultTab.value === 'column-graph' ? '字段级图谱' : '表级图谱'
    await exportBrowseLineageWorkbook({
      pngBlob,
      listRows: exportListRows.value,
      columnRelations: filteredColumnRelations.value,
      meta: {
        objectPath: displayObjectPath.value,
        direction: store.direction,
        depth: store.depth,
        graphTabLabel
      }
    })
    ElMessage.success('导出成功')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '导出失败')
  } finally {
    exporting.value = false
  }
}
</script>

<style scoped>
.browser-layout {
  display: flex;
  flex-direction: row;
  gap: 16px;
  align-items: stretch;
  height: 100%;
  min-height: 0;
}

.metadata-sidebar {
  width: 260px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  padding: 12px;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 8px;
}

.sidebar-header {
  margin-bottom: 10px;
}

.sidebar-actions {
  display: flex;
  gap: 8px;
}

.metadata-sidebar :deep(.metadata-object-tree) {
  flex: 1;
  min-height: 0;
}

.result-tabs {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.browser-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.result-empty {
  margin-top: 40px;
}

.result-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  margin-top: 8px;
}

.result-tabs :deep(.el-tabs__content) {
  flex: 1;
  min-height: 0;
}

.result-tabs :deep(.el-tab-pane) {
  height: 100%;
}

.graph-tab-pane {
  display: flex;
  flex-direction: column;
  min-height: 480px;
  height: 100%;
}

.list-tab-pane {
  overflow: auto;
  padding-bottom: 16px;
}

.query-card {
  margin-bottom: 16px;
}

.query-row {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 12px;
}

.query-row:last-child {
  margin-bottom: 0;
}

.query-options {
  padding-top: 8px;
  border-top: 1px solid var(--el-border-color-light, #ebeef5);
}

.query-field {
  display: flex;
  align-items: center;
  gap: 8px;
}

.selection-display {
  flex: 1;
  min-width: 0;
}

.field-label {
  font-size: 13px;
  color: var(--el-text-color-secondary, #606266);
  white-space: nowrap;
  min-width: 60px;
}

.object-path {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 13px;
  color: var(--el-color-primary, #409eff);
}

.object-placeholder {
  font-size: 13px;
  color: var(--el-text-color-placeholder, #a8abb2);
}

.loading-state {
  margin-top: 24px;
}

.stat-cards {
  display: flex;
  gap: 24px;
  margin-bottom: 16px;
}

.stat-group {
  flex: 1;
  display: flex;
  gap: 12px;
  align-items: center;
}

.stat-group-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #606266);
  min-width: 32px;
}

.stat-card {
  flex: 1;
  text-align: center;
  padding: 12px 8px;
  background: var(--el-color-primary-light-9, #ecf5ff);
  border-radius: 8px;
  transition: transform 0.2s;
}

.stat-card:hover {
  transform: translateY(-2px);
}

.stat-card.accent {
  background: var(--el-color-primary, #409eff);
  color: #fff;
}

.stat-value {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-label {
  font-size: 12px;
  margin-top: 4px;
  color: inherit;
  opacity: 0.8;
}

.result-table-card {
  margin-top: 16px;
}

.column-relations-card {
  margin-bottom: 16px;
}

.dir-up {
  color: var(--el-color-success, #67c23a);
  font-weight: 600;
}

.dir-down {
  color: var(--el-color-primary, #409eff);
  font-weight: 600;
}

@media (max-width: 960px) {
  .browser-layout {
    flex-direction: column;
  }

  .metadata-sidebar {
    width: 100%;
    max-height: 320px;
  }
}
</style>
