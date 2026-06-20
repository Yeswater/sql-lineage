<template>
  <PageShell layout="fill">
    <template #header>
      <div class="detail-actions">
        <el-button type="primary" @click="showSchemaDialog = true" v-if="analysisId">
          <el-icon><DataAnalysis /></el-icon> 智能建模
        </el-button>
      </div>
    </template>

    <div class="detail-body" v-loading="loading">
      <HorizontalSplitPane
        class="detail-split"
        :default-ratio="0.38"
        :min-left="280"
        :min-right="420"
        storage-key="lineage-detail-split"
      >
        <!-- 左侧：SQL、表节点、字段关系（分级展示） -->
        <template #left>
          <div class="detail-left-panel">
            <el-collapse v-model="leftSections" class="detail-left-collapse">
              <el-collapse-item name="sql">
                <template #title>
                  <div class="collapse-title-row">
                    <strong>SQL 语句</strong>
                    <el-button size="small" link type="primary" @click.stop="copySql">复制 SQL</el-button>
                  </div>
                </template>
                <div class="sql-preview-wrap">
                  <SqlPreviewCell
                    :sql="detail.analysis?.originalSql || ''"
                    :max-len="8000"
                    :lines="12"
                  />
                </div>
              </el-collapse-item>

              <el-collapse-item name="nodes">
                <template #title>
                  <strong>表节点 ({{ detail.nodes?.length || 0 }})</strong>
                </template>
                <el-table :data="detail.nodes || []" size="small" stripe>
                  <el-table-column prop="tableName" label="表名" min-width="120" />
                  <el-table-column prop="alias" label="别名" width="64" />
                  <el-table-column prop="nodeType" label="类型" width="64">
                    <template #default="{ row }">
                      <el-tag :type="row.nodeType === 'source' ? '' : 'success'" size="small">
                        {{ row.nodeType }}
                      </el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column label="置信度" width="80">
                    <template #default="{ row }">
                      <el-tag
                        v-if="row.confidence"
                        :color="confidenceColor(row.confidence)"
                        size="small"
                        style="color:#fff"
                      >
                        {{ confidenceLabel(row.confidence) }}
                      </el-tag>
                      <span v-else>-</span>
                    </template>
                  </el-table-column>
                  <el-table-column prop="columns" label="列" min-width="100" show-overflow-tooltip />
                </el-table>
              </el-collapse-item>

              <el-collapse-item name="relations">
                <template #title>
                  <strong>字段关系 ({{ detail.relations?.length || 0 }})</strong>
                </template>
                <el-table :data="detail.relations || []" size="small" stripe>
                  <el-table-column prop="sourceTable" label="源表" :min-width="LINEAGE_REL_COL.sourceTable" show-overflow-tooltip />
                  <el-table-column prop="sourceColumn" label="源列" :min-width="LINEAGE_REL_COL.sourceColumn" show-overflow-tooltip />
                  <el-table-column label="" :width="LINEAGE_REL_COL.arrow">
                    <template #default><span class="col-arrow">→</span></template>
                  </el-table-column>
                  <el-table-column prop="targetTable" label="目标表" :min-width="LINEAGE_REL_COL.targetTable" show-overflow-tooltip />
                  <el-table-column prop="targetColumn" label="目标列" :min-width="LINEAGE_REL_COL.targetColumn" show-overflow-tooltip />
                  <el-table-column prop="relationType" label="类型" :width="LINEAGE_REL_COL.relationType">
                    <template #default="{ row }">
                      <el-tag :type="relationTagType(row.relationType)" size="small">
                        {{ row.relationType }}
                      </el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column label="置信度" :width="LINEAGE_REL_COL.confidence">
                    <template #default="{ row }">
                      <span v-if="row.confidence">{{ confidenceLabel(row.confidence) }}</span>
                      <span v-else>-</span>
                    </template>
                  </el-table-column>
                  <el-table-column prop="parseSource" label="来源" :width="LINEAGE_REL_COL.parseSource">
                    <template #default="{ row }">{{ parseSourceLabel(row.parseSource) }}</template>
                  </el-table-column>
                </el-table>
              </el-collapse-item>
            </el-collapse>
          </div>
        </template>

        <!-- 右侧：摘要 + 审核 + 血缘图谱 -->
        <template #right>
          <div class="detail-right-panel">
            <el-card shadow="never" class="summary-card">
              <template #header><strong>摘要</strong></template>
              <p class="summary-text">{{ detail.analysis?.summary || '无摘要' }}</p>
              <p class="summary-meta">
                分析时间：{{ formatTime(detail.analysis?.createdAt) }}
              </p>
              <p v-if="detail.analysis?.confidence" class="summary-meta">
                置信度：{{ confidenceLabel(detail.analysis.confidence) }}
                · 来源：{{ parseSourceLabel(detail.analysis.parseSource) }}
              </p>
            </el-card>

            <el-card v-if="reviewBlocked" shadow="never" class="review-card">
              <el-alert
                type="warning"
                show-icon
                :closable="false"
                title="存在解析冲突，请先完成审核后再查看血缘图谱"
              />
              <el-button type="warning" style="margin-top: 12px" @click="goAuditPage">
                前往审核
              </el-button>
            </el-card>

            <el-card v-if="!reviewBlocked" shadow="never" class="graph-card">
              <template #header>
                <div class="graph-header">
                  <strong>血缘图谱</strong>
                  <div class="graph-toolbar">
                    <el-tag size="small">🔵 源表</el-tag>
                    <el-tag type="success" size="small">🟢 目标表</el-tag>
                    <el-tag type="warning" size="small" v-if="(detail.ingestedTables || []).length">🟣 基线表</el-tag>
                    <el-divider direction="vertical" />
                    <el-button size="small" @click="handleRefreshGraph">
                      <el-icon><Refresh /></el-icon> 刷新
                    </el-button>
                    <el-button size="small" @click="handleFitGraph">
                      <el-icon><FullScreen /></el-icon> 自动布局
                    </el-button>
                    <el-button size="small" @click="handleExportSvg">
                      <el-icon><Picture /></el-icon> SVG
                    </el-button>
                    <el-button size="small" type="primary" :loading="exportingExcel" @click="handleExportExcel">
                      <el-icon><Download /></el-icon> Excel
                    </el-button>
                    <el-button size="small" type="warning" :loading="exportingAudit" @click="handleExportAuditReport">
                      <el-icon><Document /></el-icon> 导出审计报告
                    </el-button>
                  </div>
                </div>
              </template>
              <div class="graph-body">
                <LineageGraphG6
                  ref="graphRef"
                  fill
                  :nodes="detail.nodes || []"
                  :relations="detail.relations || []"
                  :baseline-nodes="detail.ingestedTables || []"
                />
              </div>
            </el-card>

            <el-collapse v-if="!reviewBlocked && detail.conflictReview" v-model="reviewSections" class="review-collapse">
              <el-collapse-item name="review" title="冲突审核记录">
                <p class="review-link-hint">如需修改审核结果，请进入审核详情页。</p>
                <el-button size="small" type="warning" @click="goAuditPage">打开审核详情</el-button>
              </el-collapse-item>
            </el-collapse>
          </div>
        </template>
      </HorizontalSplitPane>

      <SchemaSuggestionDialog v-model="showSchemaDialog" :analysis-id="analysisId" />
    </div>
  </PageShell>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Picture,
  Download,
  Document,
  DataAnalysis,
  Refresh,
  FullScreen
} from '@element-plus/icons-vue'
import PageShell from '../components/layout/PageShell.vue'
import HorizontalSplitPane from '../components/layout/HorizontalSplitPane.vue'
import SqlPreviewCell from '../components/common/SqlPreviewCell.vue'
import { getAnalysisDetail, exportAuditReport } from '../api/lineage'
import LineageGraphG6 from '../components/lineage/LineageGraphG6.vue'
import SchemaSuggestionDialog from '../components/SchemaSuggestionDialog.vue'
import { ElMessage } from 'element-plus'
import ExcelJS from 'exceljs'
import { saveAs } from 'file-saver'
import { confidenceColor, confidenceLabel, formatTime, parseSourceLabel } from '../shared/utils'
import { LINEAGE_REL_COL } from '../shared/tableColumns'

const route = useRoute()
const router = useRouter()
const loading = ref(true)
const loadingTimeout = ref(null)
const exportingExcel = ref(false)
const exportingAudit = ref(false)
const analysisId = ref(null)
const detail = ref({})
const graphRef = ref(null)
const showSchemaDialog = ref(false)
/** 左侧折叠面板默认全部展开 */
const leftSections = ref(['sql', 'nodes', 'relations'])
const reviewSections = ref([])

/** CONFLICT 且待审：禁止查看血缘图谱 */
const reviewBlocked = computed(() => {
  const review = detail.value?.conflictReview
  const confidence = detail.value?.analysis?.confidence
  return confidence === 'CONFLICT' && review?.fixAction === 'PENDING'
})

async function reloadDetail() {
  try {
    const res = await getAnalysisDetail(route.params.id)
    detail.value = res || {}
  } catch (e) {
    console.error('[reloadDetail] 刷新失败:', e)
  }
}

function goAuditPage() {
  router.push(`/lineage/${route.params.id}/audit`)
}

function relationTagType(type) {
  const types = { select: '', join: 'warning', where: 'danger', insert: 'success', update: 'danger', delete: 'danger', expression: 'info' }
  return types[type] || 'info'
}

async function copySql() {
  const sql = detail.value?.analysis?.originalSql
  if (!sql) {
    ElMessage.warning('无可复制的 SQL')
    return
  }
  try {
    await navigator.clipboard.writeText(sql)
    ElMessage.success('SQL 已复制')
  } catch {
    ElMessage.error('复制失败')
  }
}

/** 重新渲染血缘图谱 */
function handleRefreshGraph() {
  graphRef.value?.renderGraph()
}

/** 自动布局：缩放至可视区域 */
function handleFitGraph() {
  graphRef.value?.fitGraph()
}

/**
 * 导出为 SVG 文件
 */
function handleExportSvg() {
  const id = route.params.id
  graphRef.value?.exportSvg(`sql-lineage-${id}.svg`)
  ElMessage.success('SVG 已导出')
}

/**
 * 导出为 Excel，嵌入图谱 PNG + 节点/关系/SQL Sheet
 */
async function handleExportExcel() {
  if (!detail.value.analysis) {
    ElMessage.warning('无数据可导出')
    return
  }

  exportingExcel.value = true
  try {
    const workbook = new ExcelJS.Workbook()
    workbook.creator = 'SQL Lineage Analyzer'
    workbook.created = new Date()

    // ---------- Sheet 1: 血缘图谱访问链接 ----------
    const graphSheet = workbook.addWorksheet('血缘图谱', {
      properties: { tabColor: { argb: 'FF1565C0' } }
    })
    graphSheet.columns = [
      { header: '说明', key: 'desc', width: 24 },
      { header: '访问链接', key: 'url', width: 72 }
    ]
    graphSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
    graphSheet.getRow(1).fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF1565C0' } }
    const graphUrl = `${window.location.origin}/lineage/${route.params.id}`
    graphSheet.addRow({ desc: '在线血缘图谱（浏览器打开）', url: graphUrl })
    const linkCell = graphSheet.getCell('B2')
    linkCell.value = { text: graphUrl, hyperlink: graphUrl }
    linkCell.font = { color: { argb: 'FF1565C0' }, underline: true }

    // ---------- Sheet 2: 表节点 ----------
    const nodeSheet = workbook.addWorksheet('表节点', {
      properties: { tabColor: { argb: 'FF2E7D32' } }
    })
    nodeSheet.columns = [
      { header: '表名', key: 'tableName', width: 24 },
      { header: '别名', key: 'alias', width: 16 },
      { header: '类型', key: 'nodeType', width: 12 },
      { header: '列', key: 'columns', width: 40 }
    ]
    nodeSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
    nodeSheet.getRow(1).fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF2E7D32' } }

    const nodes = detail.value.nodes || []
    nodes.forEach((n) => {
      nodeSheet.addRow({
        tableName: n.tableName,
        alias: n.alias || '',
        nodeType: n.nodeType,
        columns: n.columns || ''
      })
    })

    // ---------- Sheet 3: 字段关系 ----------
    const relSheet = workbook.addWorksheet('字段关系', {
      properties: { tabColor: { argb: 'FFE65100' } }
    })
    relSheet.columns = [
      { header: '源表', key: 'sourceTable', width: 20 },
      { header: '源列', key: 'sourceColumn', width: 18 },
      { header: '目标表', key: 'targetTable', width: 20 },
      { header: '目标列', key: 'targetColumn', width: 18 },
      { header: '关系类型', key: 'relationType', width: 14 },
      { header: '置信度', key: 'confidence', width: 16 }
    ]
    relSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
    relSheet.getRow(1).fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FFE65100' } }

    const relations = detail.value.relations || []
    relations.forEach((r) => {
      relSheet.addRow({
        sourceTable: r.sourceTable,
        sourceColumn: r.sourceColumn || '',
        targetTable: r.targetTable,
        targetColumn: r.targetColumn || '',
        relationType: r.relationType || '',
        confidence: confidenceLabel(r.confidence)
      })
    })

    // ---------- Sheet 4: 解析元信息 ----------
    const metaSheet = workbook.addWorksheet('解析元信息', {
      properties: { tabColor: { argb: 'FF00838F' } }
    })
    metaSheet.columns = [
      { header: '属性', key: 'key', width: 22 },
      { header: '值', key: 'value', width: 60 }
    ]
    metaSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
    metaSheet.getRow(1).fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF00838F' } }

    const analysis = detail.value.analysis || {}
    const tableNodes = detail.value.nodes || []
    const lineageRelations = detail.value.relations || []
    const sqlText = analysis.originalSql || ''
    const sqlLines = sqlText.split('\n').length
    const sqlCharCount = sqlText.length

    const sourceNodes = tableNodes.filter((n) => n.nodeType === 'source')
    const targetNodes = tableNodes.filter((n) => n.nodeType !== 'source')

    metaSheet.addRow(['分析 ID', analysis.id || '-'])
    metaSheet.addRow(['SQL 行数', sqlLines])
    metaSheet.addRow(['SQL 字符数', sqlCharCount])
    metaSheet.addRow(['源表数量', sourceNodes.length])
    metaSheet.addRow(['目标表数量', targetNodes.length])
    metaSheet.addRow(['表节点总数', tableNodes.length])
    metaSheet.addRow(['字段关系数量', lineageRelations.length])
    metaSheet.addRow(['整体置信度', confidenceLabel(analysis.confidence)])
    metaSheet.addRow(['分析时间', formatTime(analysis.createdAt)])
    metaSheet.addRow(['摘要', analysis.summary || '-'])

    for (let i = 2; i <= metaSheet.rowCount; i++) {
      metaSheet.getRow(i).getCell(2).alignment = { wrapText: true, vertical: 'top' }
    }

    // ---------- Sheet 5: 列可选项 ----------
    const colSheet = workbook.addWorksheet('列可选项', {
      properties: { tabColor: { argb: 'FF6A1B9A' } }
    })
    colSheet.columns = [
      { header: '列名', key: 'columnName', width: 24 },
      { header: '所属表', key: 'table', width: 24 },
      { header: '节点类型', key: 'nodeType', width: 12 },
      { header: '关联关系类型', key: 'relationType', width: 14 }
    ]
    colSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
    colSheet.getRow(1).fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF6A1B9A' } }

    const addedCols = new Set()
    tableNodes.forEach((n) => {
      const cols = n.columns
        ? n.columns.split(',').map((c) => c.trim()).filter(Boolean)
        : []
      cols.forEach((col) => {
        const key = `${n.tableName}::${col}`
        if (!addedCols.has(key)) {
          addedCols.add(key)
          colSheet.addRow({
            columnName: col,
            table: n.tableName,
            nodeType: n.nodeType,
            relationType: ''
          })
        }
      })
    })

    lineageRelations.forEach((r) => {
      ;[r.sourceColumn, r.targetColumn].forEach((col, ci) => {
        if (!col || !col.trim()) return
        const tbl = ci === 0 ? r.sourceTable : r.targetTable
        const key = `${tbl}::${col.trim()}`
        if (!addedCols.has(key)) {
          addedCols.add(key)
          colSheet.addRow({
            columnName: col.trim(),
            table: tbl,
            nodeType: '',
            relationType: r.relationType || ''
          })
        }
      })
    })

    const colRowCount = Math.max(0, colSheet.rowCount - 1)
    if (colRowCount > 0) {
      const colRows = (colSheet.getRows(2, colRowCount) || []).filter(Boolean)
      colRows.sort((a, b) => {
        const ca = (a.getCell(1).value || '').toString()
        const cb = (b.getCell(1).value || '').toString()
        return ca.localeCompare(cb)
      })
      colRows.forEach((row, idx) => {
        colSheet.getRow(idx + 2).getCell(1).value = row.getCell(1).value
        colSheet.getRow(idx + 2).getCell(2).value = row.getCell(2).value
        colSheet.getRow(idx + 2).getCell(3).value = row.getCell(3).value
        colSheet.getRow(idx + 2).getCell(4).value = row.getCell(4).value
      })
    }

    // ---------- Sheet 6: SQL 语句 ----------
    const sqlSheet = workbook.addWorksheet('SQL 语句', {
      properties: { tabColor: { argb: 'FF1565C0' } }
    })

    sqlSheet.getCell('A1').value = '字段'
    sqlSheet.getCell('B1').value = '内容'
    sqlSheet.getRow(1).font = { bold: true }
    sqlSheet.getColumn('A').width = 14
    sqlSheet.getColumn('B').width = 80

    sqlSheet.addRow(['原始 SQL', analysis.originalSql || ''])
    sqlSheet.addRow(['摘要', analysis.summary || ''])
    sqlSheet.addRow(['分析时间', formatTime(analysis.createdAt) || ''])

    sqlSheet.getCell('B2').alignment = { wrapText: true, vertical: 'top' }
    sqlSheet.getRow(2).height = 200

    const buffer = await workbook.xlsx.writeBuffer()
    saveAs(new Blob([buffer]), `sql-lineage-${route.params.id}.xlsx`)
    ElMessage.success('Excel 已导出')
  } catch (e) {
    console.error('导出 Excel 失败', e)
    ElMessage.error('导出失败: ' + (e.message || '未知错误'))
  } finally {
    exportingExcel.value = false
  }
}

/**
 * 导出审计报告 XLSX（由后端生成，前端直接下载 blob）
 */
async function handleExportAuditReport() {
  exportingAudit.value = true
  try {
    const response = await exportAuditReport(route.params.id)
    const dateStr = new Date().toISOString().slice(0, 10).replace(/-/g, '')
    const filename = `lineage-audit-${route.params.id}-${dateStr}.xlsx`
    saveAs(new Blob([response.data]), filename)
    ElMessage.success('审计报告已导出')
  } catch (e) {
    console.error('导出审计报告失败', e)
    ElMessage.error('导出审计报告失败: ' + (e.message || '未知错误'))
  } finally {
    exportingAudit.value = false
  }
}

onMounted(async () => {
  analysisId.value = Number(route.params.id)
  loadingTimeout.value = setTimeout(() => {
    loading.value = false
    ElMessage.warning('请求超时，请检查后端服务是否正常运行')
  }, 15000)

  try {
    const res = await getAnalysisDetail(route.params.id)
    detail.value = res || {}
  } catch (e) {
    console.error('[getAnalysisDetail] 加载分析详情失败:', e)
    ElMessage.error('加载分析详情失败')
  } finally {
    clearTimeout(loadingTimeout.value)
    loadingTimeout.value = null
    loading.value = false
  }
})

onBeforeUnmount(() => {
  if (loadingTimeout.value) clearTimeout(loadingTimeout.value)
})
</script>

<style scoped>
.detail-actions {
  display: flex;
  gap: 12px;
}

.detail-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.detail-split {
  flex: 1;
  min-height: 0;
}

.detail-left-panel {
  height: 100%;
  overflow-y: auto;
  padding: 0 4px 8px 0;
}

.detail-left-collapse {
  border: none;
}

.detail-left-collapse :deep(.el-collapse-item__header) {
  padding-left: 4px;
  font-size: 14px;
}

.detail-left-collapse :deep(.el-collapse-item__content) {
  padding-bottom: 12px;
}

.collapse-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding-right: 8px;
}

.sql-preview-wrap {
  padding: 0 4px;
}

.detail-right-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-left: 4px;
}

.summary-card {
  flex-shrink: 0;
}

.summary-card :deep(.el-card__body) {
  padding-top: 8px;
  padding-bottom: 12px;
}

.summary-text {
  margin: 0 0 8px;
  line-height: 1.6;
}

.summary-meta {
  margin: 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.graph-card {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.review-card {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.review-collapse {
  margin-top: 8px;
  flex-shrink: 0;
}

.review-collapse :deep(.el-collapse-item__header) {
  font-size: 13px;
  font-weight: 600;
}

.review-link-hint {
  margin: 0 0 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.graph-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding-top: 0;
}

.graph-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.graph-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.graph-body {
  flex: 1;
  min-height: 0;
}
</style>
