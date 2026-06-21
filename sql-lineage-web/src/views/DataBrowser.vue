<template>
  <PageShell layout="fill" class="data-browser-shell">
    <div class="browser-layout">
      <!-- 左侧：全部数据源元数据树 -->
      <aside class="metadata-sidebar">
        <div class="sidebar-header">
          <label class="field-label">数据源与对象</label>
          <div class="sidebar-actions">
            <el-button size="small" @click="drawerVisible = true">管理</el-button>
            <el-button
              size="small"
              type="primary"
              :loading="syncingCurrent"
              :disabled="!store.datasourceId"
              @click="syncCurrentDatasource"
            >
              同步
            </el-button>
          </div>
        </div>
        <AllDatasourceMetadataTree
          ref="metadataTreeRef"
          :datasources="datasources"
          :selected-datasource-id="store.datasourceId"
          :selected-table="store.tableName"
          :selected-column="store.columnName"
          @select="onTreeSelect"
        />
      </aside>

      <!-- 右侧：全局图谱 / 单表血缘 -->
      <main class="browser-main">
        <el-card shadow="never" class="query-card">
          <div class="query-row">
            <div class="query-field selection-display">
              <label class="field-label">当前对象</label>
              <span v-if="store.tableName" class="object-path">{{ displayObjectPath }}</span>
              <span v-else-if="store.datasourceId" class="object-placeholder">
                {{ globalSummary || '全局表级血缘 · 点击节点或左侧表进入详情' }}
              </span>
              <span v-else class="object-placeholder">{{ selectionHint }}</span>
            </div>
            <el-button v-if="store.hasTableFocus" @click="backToGlobal">
              返回全局
            </el-button>
            <el-button
              v-if="store.hasTableFocus"
              type="primary"
              :loading="narrativeLoading"
              @click="openNarrativeReport(LineageNarrativeDirection.DOWN)"
            >
              生成影响报告
            </el-button>
            <el-button
              v-if="store.hasTableFocus"
              :loading="narrativeLoading"
              @click="openNarrativeReport(LineageNarrativeDirection.UP)"
            >
              生成溯源报告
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
            <div class="query-field query-field-edge-types">
              <label class="field-label">边类型</label>
              <el-select
                v-model="store.edgeTypeFilter"
                multiple
                collapse-tags
                collapse-tags-tooltip
                clearable
                filterable
                size="small"
                placeholder="全部类型"
                style="min-width: 220px"
              >
                <el-option
                  v-for="type in relationTypeOptions"
                  :key="type"
                  :label="type"
                  :value="type"
                />
              </el-select>
            </div>
            <template v-if="!store.hasTableFocus">
              <div class="query-field">
                <label class="field-label">未关联表</label>
                <el-switch
                  v-model="store.showGlobalIsolatedNodes"
                  inline-prompt
                  active-text="显示"
                  inactive-text="隐藏"
                />
              </div>
              <div class="query-field query-field-anchor">
                <label class="field-label">连通分量</label>
                <el-select
                  v-model="store.globalAnchorTable"
                  clearable
                  filterable
                  size="small"
                  placeholder="全部集群"
                  style="min-width: 180px"
                >
                  <el-option
                    v-for="name in globalAnchorOptions"
                    :key="name"
                    :label="name"
                    :value="name"
                  />
                </el-select>
              </div>
            </template>
          </div>
        </el-card>

        <!-- 全局表级图谱 -->
        <div
          v-if="!store.hasTableFocus"
          v-loading="store.globalLoading"
          class="global-panel"
        >
          <el-alert
            v-if="store.globalError"
            :title="store.globalError"
            type="warning"
            show-icon
            style="margin-bottom: 8px"
          />
          <el-empty
            v-else-if="!store.datasourceId"
            description="请从左侧选择数据源，查看全局表级血缘"
            class="result-empty"
          />
          <el-empty
            v-else-if="!globalGraphHasData && !store.globalLoading"
            description="当前数据源范围内暂无表级血缘，请同步元数据或导入 SQL 分析"
            class="result-empty"
          />
          <LineageGraphG6
            v-else
            ref="globalGraphRef"
            layout-mode="global"
            fill
            :render-key="globalRenderKey"
            :global-nodes="store.globalGraph?.nodes || []"
            :global-edges="store.globalGraph?.edges || []"
            :edge-type-filter="store.edgeTypeFilter"
            :show-global-isolated-nodes="store.showGlobalIsolatedNodes"
            :global-anchor-table="store.globalAnchorTable"
            @node-click="onGlobalNodeClick"
          />
        </div>

        <!-- 单表聚焦视图 -->
        <template v-else>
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
              <el-button size="small" type="danger" @click="runLineageFetch">重试</el-button>
            </template>
          </el-alert>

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
                  :edge-type-filter="store.edgeTypeFilter"
                  :upstream="store.result?.upstream || []"
                  :downstream="store.result?.downstream || []"
                  :table-edges="store.result?.tableEdges || []"
                  @node-click="onFocusGraphNodeClick"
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
                  :edge-type-filter="store.edgeTypeFilter"
                  :column-relations="store.columnRelations"
                  @node-click="onFocusGraphNodeClick"
                />
                <el-empty v-else description="请从左侧树选择列查看字段级血缘" />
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
                    <el-table-column prop="sourceTable" label="源表" :min-width="LINEAGE_REL_COL.sourceTable" show-overflow-tooltip />
                    <el-table-column prop="sourceColumn" label="源列" :min-width="LINEAGE_REL_COL.sourceColumn" show-overflow-tooltip />
                    <el-table-column prop="targetTable" label="目标表" :min-width="LINEAGE_REL_COL.targetTable" show-overflow-tooltip />
                    <el-table-column prop="targetColumn" label="目标列" :min-width="LINEAGE_REL_COL.targetColumn" show-overflow-tooltip />
                    <el-table-column prop="relationType" label="关系类型" :width="LINEAGE_REL_COL.relationType" />
                  </el-table>
                </el-card>

                <el-card shadow="never" class="result-table-card">
                  <el-table :data="filteredResults" stripe style="width: 100%" @sort-change="handleSortChange">
                    <el-table-column label="方向" width="80" prop="directionText" sortable="custom">
                      <template #default="{ row }">
                        <span :class="row.direction === 'upstream' ? 'dir-up' : 'dir-down'">
                          {{ row.directionText }}
                        </span>
                      </template>
                    </el-table-column>
                    <el-table-column label="表名" prop="tableName" min-width="160" sortable="custom" />
                    <el-table-column label="距离" width="72" prop="depth" sortable="custom" />
                    <el-table-column label="关系类型" width="120" prop="relationType" sortable="custom" />
                    <el-table-column label="操作" width="90" fixed="right">
                      <template #default="{ row }">
                        <el-button text size="small" @click="focusTable(row.tableName)">聚焦</el-button>
                      </template>
                    </el-table-column>
                  </el-table>
                </el-card>
              </el-tab-pane>
            </el-tabs>
          </div>
        </template>
      </main>
    </div>

    <DatasourceManageDrawer
      v-model:visible="drawerVisible"
      @changed="onDatasourceListChanged"
      @synced="onDatasourceSynced"
    />
    <LineageNarrativeDialog ref="narrativeDialogRef" />
  </PageShell>
</template>

<script setup>
import { computed, ref, onMounted, watch, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageShell from '../components/layout/PageShell.vue'
import { useLineageBrowseStore } from '../stores/lineageBrowse'
import { listDatasources, syncDatasourceMetadata } from '../api/datasource'
import AllDatasourceMetadataTree from '../components/metadata/AllDatasourceMetadataTree.vue'
import DatasourceManageDrawer from '../components/datasource/DatasourceManageDrawer.vue'
import LineageGraphG6 from '../components/lineage/LineageGraphG6.vue'
import LineageNarrativeDialog from '../components/lineage/LineageNarrativeDialog.vue'
import { LineageNarrativeDirection } from '../api/ai'
import { formatBrowseObjectPath } from '../shared/lineageGraphAdapter'
import {
  buildBrowseListRows,
  collectRelationTypes,
  filterColumnRelationsByDirection,
  filterEdgesByRelationTypes,
  pruneGlobalGraphByEdgeTypes,
  applyGlobalGraphDisplayFilters
} from '../shared/browseLineageFilters'
import { exportBrowseLineageWorkbook, buildBrowseGraphUrl } from '../shared/browseLineageExport'
import { LINEAGE_REL_COL } from '../shared/tableColumns'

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
const globalRenderKey = ref(0)
const exporting = ref(false)
const tableGraphRef = ref(null)
const columnGraphRef = ref(null)
const globalGraphRef = ref(null)
const narrativeDialogRef = ref(null)
const narrativeLoading = ref(false)

function openNarrativeReport(direction) {
  if (!store.tableName) return
  narrativeLoading.value = true
  narrativeDialogRef.value?.open(store.tableName, direction)
  narrativeLoading.value = false
}

const displayObjectPath = computed(() =>
  formatBrowseObjectPath(store.schemaName, store.tableName, store.columnName)
)

const globalSummary = computed(() => store.globalGraph?.summary || '')

function resolveGlobalGraphData() {
  const edgeFiltered = pruneGlobalGraphByEdgeTypes(
    store.globalGraph?.nodes || [],
    store.globalGraph?.edges || [],
    store.edgeTypeFilter
  )
  return applyGlobalGraphDisplayFilters(
    edgeFiltered.nodes,
    edgeFiltered.edges,
    {
      showIsolatedNodes: store.showGlobalIsolatedNodes,
      anchorTable: store.globalAnchorTable
    }
  )
}

const globalGraphHasData = computed(() => {
  const { nodes, edges } = resolveGlobalGraphData()
  return nodes.length > 0 && edges.length > 0
})

const globalAnchorOptions = computed(() => {
  const edgeFiltered = pruneGlobalGraphByEdgeTypes(
    store.globalGraph?.nodes || [],
    store.globalGraph?.edges || [],
    store.edgeTypeFilter
  )
  const { nodes } = applyGlobalGraphDisplayFilters(
    edgeFiltered.nodes,
    edgeFiltered.edges,
    { showIsolatedNodes: store.showGlobalIsolatedNodes }
  )
  return nodes
    .map(item => String(item.tableName || ''))
    .filter(Boolean)
    .sort((a, b) => a.localeCompare(b))
})

const relationTypeOptions = computed(() =>
  collectRelationTypes(
    store.globalGraph?.edges,
    store.result?.tableEdges,
    store.columnRelations,
    store.result?.upstream,
    store.result?.downstream
  )
)

const hasColumnGraph = computed(() =>
  !!store.columnName && (store.columnRelations?.length || 0) > 0
)

const selectionHint = computed(() => '请从左侧树选择数据源')

const filteredColumnRelations = computed(() => {
  const relations = filterColumnRelationsByDirection(
    store.columnRelations,
    store.tableName,
    store.columnName,
    store.direction
  )
  return filterEdgesByRelationTypes(relations, store.edgeTypeFilter)
})

const exportListRows = computed(() => {
  const rows = buildBrowseListRows(
    store.result?.upstream || [],
    store.result?.downstream || [],
    store.direction,
    store.depth
  )
  return filterEdgesByRelationTypes(rows, store.edgeTypeFilter)
})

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

/** 树点选：数据源 / 表 / 列 */
function onTreeSelect({ datasourceId, schema, table, column }) {
  const dsChanged = datasourceId && datasourceId !== store.datasourceId
  if (datasourceId) {
    store.datasourceId = datasourceId
  }
  if (dsChanged && !table) {
    store.clearTableFocus()
    refreshGlobalGraph()
    return
  }
  store.schemaName = schema || ''
  store.tableName = table || ''
  store.columnName = column || ''
}

function onGlobalNodeClick(tableName) {
  if (!tableName) return
  focusTable(tableName, true)
}

function onFocusGraphNodeClick(tableName) {
  if (!tableName || tableName === store.tableName) return
  focusTable(tableName, true)
}

function focusTable(tableName, triggerFetch = false) {
  if (!tableName) return
  store.columnName = ''
  store.tableName = tableName
  if (tableName.includes('.')) {
    store.schemaName = tableName.split('.')[0]
  }
  if (triggerFetch) {
    runLineageFetch()
  }
}

function backToGlobal() {
  store.clearTableFocus()
  globalRenderKey.value += 1
  refreshGlobalGraph()
}

async function refreshGlobalGraph() {
  if (!store.datasourceId) return
  await store.fetchGlobalGraph()
  globalRenderKey.value += 1
}

async function runLineageFetch() {
  await store.fetchLineage()
  graphRenderKey.value += 1
  if (hasColumnGraph.value) {
    resultTab.value = 'column-graph'
  } else {
    resultTab.value = 'table-graph'
  }
}

async function syncCurrentDatasource() {
  if (!store.datasourceId) return
  syncingCurrent.value = true
  try {
    const result = await syncDatasourceMetadata(store.datasourceId)
    ElMessage.success(`同步完成：新增/更新 ${result.syncedTables} 表`)
    metadataTreeRef.value?.refresh()
    await refreshGlobalGraph()
  } catch (e) {
    ElMessage.error(e?.message || '同步失败')
  } finally {
    syncingCurrent.value = false
  }
}

async function onDatasourceListChanged() {
  await loadDatasources()
  metadataTreeRef.value?.refresh()
  if (store.datasourceId && !datasources.value.some(ds => ds.id === store.datasourceId)) {
    store.datasourceId = datasources.value[0]?.id ?? null
    store.clearTableFocus()
  }
  await refreshGlobalGraph()
}

function onDatasourceSynced() {
  metadataTreeRef.value?.refresh()
  refreshGlobalGraph()
}

watch(() => route.query.manage, (v) => {
  if (v === 'datasource') drawerVisible.value = true
}, { immediate: true })

watch(() => route.query, (q) => {
  if (q.table) store.tableName = String(q.table)
  if (q.column) store.columnName = String(q.column)
  if (q.tab === 'column-graph' || q.tab === 'table-graph') {
    resultTab.value = String(q.tab)
  }
}, { immediate: true })

/** 选中表/列后自动加载血缘 */
watch(
  () => [store.tableName, store.columnName],
  ([table, column], [prevTable, prevColumn]) => {
    if (!table) return
    if (table === prevTable && column === prevColumn && store.result) return
    runLineageFetch()
  }
)

/** 视图模式 / 深度 / 边类型 / 全局展示策略变更：仅前端重绘，不重复请求 */
watch(
  [
    () => store.direction,
    () => store.depth,
    () => store.edgeTypeFilter,
    () => store.showGlobalIsolatedNodes,
    () => store.globalAnchorTable
  ],
  () => {
    graphRenderKey.value += 1
    if (!store.hasTableFocus) {
      globalRenderKey.value += 1
    }
  },
  { deep: true }
)

watch(
  () => store.datasourceId,
  async (id, prev) => {
    if (!id || id === prev) return
    await refreshGlobalGraph()
  }
)

onMounted(async () => {
  await loadDatasources()
  if (!store.datasourceId && datasources.value.length) {
    store.datasourceId = datasources.value[0].id
  }
  if (store.datasourceId) {
    await refreshGlobalGraph()
  }
  if (store.tableName) {
    await runLineageFetch()
  }
})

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

async function handleExport() {
  if (!store.result) {
    ElMessage.warning('请先选择表并加载血缘')
    return
  }
  exporting.value = true
  try {
    const graphTab = resultTab.value === 'column-graph' ? 'column-graph' : 'table-graph'
    const graphTabLabel = graphTab === 'column-graph' ? '字段级图谱' : '表级图谱'
    await exportBrowseLineageWorkbook({
      listRows: exportListRows.value,
      columnRelations: filteredColumnRelations.value,
      meta: {
        objectPath: displayObjectPath.value,
        direction: store.direction,
        depth: store.depth,
        graphTabLabel,
        graphUrl: buildBrowseGraphUrl({
          tableName: store.tableName,
          columnName: store.columnName,
          tab: graphTab
        })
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
  width: 280px;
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
  margin-top: 8px;
}

.metadata-sidebar :deep(.all-datasource-tree) {
  flex: 1;
  min-height: 0;
}

.browser-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.global-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
  margin-top: 8px;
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

.result-tabs {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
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
  min-width: 72px;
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
