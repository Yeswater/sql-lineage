<template>
  <PageShell layout="fill">
    <div class="detail-body" v-loading="loading">
      <div class="detail-toolbar">
        <el-button size="small" @click="detailDrawerOpen = true">SQL 与明细</el-button>
        <el-button v-if="showCopilotEntry" size="small" @click="copilotDrawerOpen = true">
          审核 Copilot
        </el-button>
      </div>

      <div class="detail-main">
        <PageCard v-if="showConflictRightPane" flat class="detail-conflict-main">
          <VerticalSplitPane
            class="detail-right-conflict__split detail-right-split"
            :default-ratio="0.5"
            :min-top="160"
            :min-bottom="160"
            storage-key="lineage-detail-conflict-split"
          >
            <template #top>
              <ConflictSideResultPanel
                title="解析引擎"
                :summary="detail.conflictReview?.parserSummary"
                :relations="detail.conflictReview?.parserRelations || []"
              />
            </template>
            <template #bottom>
              <div class="detail-right-conflict__bottom">
                <ConflictSideResultPanel
                  class="detail-right-conflict__ai-panel"
                  title="AI 分析"
                  :summary="detail.conflictReview?.aiSummary"
                  :relations="detail.conflictReview?.aiRelations || []"
                />
                <div v-if="reviewBlocked && detail.conflictReview" class="detail-review-footer">
                  <el-input
                    v-model="manualComment"
                    type="textarea"
                    :rows="2"
                    placeholder="审核备注（可选）"
                    size="small"
                  />
                  <div class="detail-review-footer__actions">
                    <el-button
                      size="small"
                      type="primary"
                      :loading="manualSubmitting"
                      @click="submitManualResolve('PARSER')"
                    >
                      采纳解析器
                    </el-button>
                    <el-button
                      size="small"
                      type="success"
                      :loading="manualSubmitting"
                      @click="submitManualResolve('AI')"
                    >
                      采纳 AI
                    </el-button>
                    <el-button
                      size="small"
                      :loading="manualSubmitting"
                      @click="submitManualResolve('REJECT')"
                    >
                      忽略冲突
                    </el-button>
                  </div>
                </div>
              </div>
            </template>
          </VerticalSplitPane>
        </PageCard>

        <PageCard v-else flat class="detail-graph-main">
          <div class="graph-card-wrap">
            <div class="graph-header">
              <div class="graph-header__summary">
                <strong>血缘图谱</strong>
                <el-tooltip
                  v-if="detail.analysis?.summary"
                  :content="detail.analysis.summary"
                  placement="bottom-start"
                  :show-after="300"
                >
                  <span class="graph-summary-inline">
                    {{ detail.analysis.summary }}
                  </span>
                </el-tooltip>
                <span v-if="detail.analysis?.confidence" class="graph-meta-inline">
                  · {{ confidenceLabel(detail.analysis.confidence) }}
                  · {{ formatTime(detail.analysis?.createdAt) }}
                </span>
              </div>
              <div class="graph-toolbar">
                <el-button size="small" @click="handleRefreshGraph">
                  <el-icon><Refresh /></el-icon> 刷新
                </el-button>
                <el-button size="small" @click="handleFitGraph">
                  <el-icon><FullScreen /></el-icon> 自动布局
                </el-button>
                <el-dropdown trigger="click" @command="handleExportCommand">
                  <el-button size="small" type="primary" :loading="exportingExcel">
                    <el-icon><Download /></el-icon> 导出
                    <el-icon class="el-icon--right"><ArrowDown /></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="excel">
                        导出 Excel（明细 + 审计报告）
                      </el-dropdown-item>
                      <el-dropdown-item divided command="graph-png">
                        导出图谱 · PNG（高清，兼容最好）
                      </el-dropdown-item>
                      <el-dropdown-item command="graph-jpeg">
                        导出图谱 · JPEG（体积小，有损）
                      </el-dropdown-item>
                      <el-dropdown-item command="graph-svg">
                        导出图谱 · SVG（矢量，可编辑）
                      </el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </div>
            <div class="graph-body">
              <el-alert
                v-if="unlinkedAnalysisTables.length"
                type="info"
                :closable="false"
                show-icon
                class="graph-unlinked-alert"
                :title="`有 ${unlinkedAnalysisTables.length} 张表未解析出字段级血缘关系，已在图谱中以灰色弱化展示；完整列表见「SQL 与明细」抽屉中的表节点 Tab`"
              />
              <LineageGraphG6
                ref="graphRef"
                fill
                layout-mode="analysis"
                :show-baseline-legend="(detail.ingestedTables || []).length > 0"
                :nodes="detail.nodes || []"
                :relations="detail.relations || []"
                :baseline-nodes="detail.ingestedTables || []"
                @node-click="handleGraphNodeClick"
              />
            </div>
          </div>
        </PageCard>
      </div>

      <ContextDrawer
        v-model="detailDrawerOpen"
        title="SQL 与明细"
        size="min(92vw, 520px)"
        storage-key="lineage-detail-sql-drawer-width"
      >
        <div class="detail-drawer-panel">
          <div class="left-tabs">
            <el-radio-group v-model="leftTab" size="small">
              <el-radio-button value="sql">SQL 语句</el-radio-button>
              <el-radio-button value="nodes">
                表节点 ({{ detail.nodes?.length || 0 }})
              </el-radio-button>
              <el-radio-button value="relations">
                字段关系 ({{ detail.relations?.length || 0 }})
              </el-radio-button>
              <el-radio-button value="schema" :disabled="!analysisId">智能建模</el-radio-button>
              <el-radio-button v-if="detail.conflictReview" value="review">冲突审核</el-radio-button>
            </el-radio-group>
          </div>

          <div class="left-tab-content">
            <div v-show="leftTab === 'sql' || leftTab === 'review'" class="left-tab-pane">
              <el-alert
                v-if="selectedNodeProvenance"
                type="info"
                :closable="false"
                show-icon
                class="sql-provenance-alert"
                :title="`${selectedNodeProvenance.statementLabel} · ${selectedNodeLabel}`"
              >
                <template #default>
                  <p class="sql-provenance-snippet">{{ selectedNodeProvenance.snippetPreview }}</p>
                  <p v-if="!selectedNodeProvenance.highlight" class="sql-provenance-hint">
                    未精确匹配字符区间，已展示所属语句片段
                  </p>
                </template>
              </el-alert>
              <div v-if="sqlStats.charCount" class="sql-stats-bar">
                <span class="sql-stats-text">共 {{ sqlStats.lineCount }} 行 / {{ sqlStats.charCount }} 字符</span>
                <el-button size="small" @click="downloadSqlFile">
                  <el-icon><Download /></el-icon>
                  下载 SQL 文件
                </el-button>
                <el-alert
                  v-if="sqlExceedsAiLimit"
                  type="warning"
                  :closable="false"
                  show-icon
                  title="当前 SQL 超过 AI 输入上限，分析时将被截断；可在系统设置 → AI 模型配置中调整"
                  class="sql-limit-alert"
                />
              </div>
              <SqlCodeMirror
                :sql="detail.analysis?.originalSql || ''"
                dialect="postgresql"
                title="原始 SQL"
                :highlight-range="sqlHighlightRange"
              />
            </div>

            <div v-show="leftTab === 'nodes'" class="left-tab-pane">
              <TableScrollWrap v-slot="{ tableHeight }">
                <el-table
                  :data="detail.nodes || []"
                  size="small"
                  stripe
                  :height="tableHeight"
                  style="width: 100%"
                >
                  <el-table-column prop="tableName" label="表名" min-width="120" show-overflow-tooltip />
                  <el-table-column prop="alias" label="别名" width="64" />
                  <el-table-column label="来源语句" width="88">
                    <template #default="{ row }">
                      <el-button
                        v-if="rowStatementLabel(row)"
                        link
                        type="primary"
                        size="small"
                        @click="focusNodeInSql(row)"
                      >
                        {{ rowStatementLabel(row) }}
                      </el-button>
                      <span v-else>-</span>
                    </template>
                  </el-table-column>
                  <el-table-column prop="nodeType" label="类型" width="72">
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
              </TableScrollWrap>
            </div>

            <div v-show="leftTab === 'relations'" class="left-tab-pane">
              <TableScrollWrap v-slot="{ tableHeight }">
                <el-table
                  :data="detail.relations || []"
                  size="small"
                  stripe
                  :height="tableHeight"
                  style="width: 100%"
                >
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
              </TableScrollWrap>
            </div>

            <div v-show="leftTab === 'schema'" class="left-tab-pane left-tab-pane--schema">
              <el-empty v-if="!analysisId" description="无分析记录" :image-size="64" />
              <SchemaSuggestionPanel
                v-else
                :analysis-id="analysisId"
                :active="leftTab === 'schema'"
              />
            </div>
          </div>
        </div>
      </ContextDrawer>

      <ContextDrawer
        v-model="copilotDrawerOpen"
        title="审核 Copilot"
        size="min(92vw, 420px)"
        storage-key="lineage-detail-copilot-drawer-width"
      >
        <AuditCopilotPanel :analysis-id="analysisId" />
      </ContextDrawer>
    </div>
  </PageShell>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import {
  Download,
  Refresh,
  FullScreen,
  ArrowDown
} from '@element-plus/icons-vue'
import PageShell from '../components/layout/PageShell.vue'
import PageCard from '../components/layout/PageCard.vue'
import ContextDrawer from '../components/layout/ContextDrawer.vue'
import VerticalSplitPane from '../components/layout/VerticalSplitPane.vue'
import TableScrollWrap from '../components/layout/TableScrollWrap.vue'
import SqlCodeMirror from '../components/common/SqlCodeMirror.vue'
import ConflictSideResultPanel from '../components/lineage/ConflictSideResultPanel.vue'
import AuditCopilotPanel from '../components/lineage/AuditCopilotPanel.vue'
import SchemaSuggestionPanel from '../components/lineage/SchemaSuggestionPanel.vue'
import { getAnalysisDetail, exportAuditReport } from '../api/lineage'
import { manualResolveConflict } from '../api/ai'
import LineageGraphG6 from '../components/lineage/LineageGraphG6.vue'
import { useAnalysisStore } from '../stores/analysisStore'
import { ElMessage } from 'element-plus'
import ExcelJS from 'exceljs'
import { saveAs } from 'file-saver'
import { applySafeExcelCell, applyUrlExcelCell, sanitizeExcelCellValue } from '../shared/excelSafeCell'
import { confidenceColor, confidenceLabel, formatTime, parseSourceLabel } from '../shared/utils'
import { LINEAGE_REL_COL } from '../shared/tableColumns'
import { collectUnlinkedAnalysisTables } from '../shared/lineageGraphAdapter'
import {
  buildNodeSqlProvenanceView,
  resolveAnalysisNodeByTableName
} from '../shared/nodeSqlProvenance'

const route = useRoute()
const analysisStore = useAnalysisStore()
const loading = ref(true)
const loadingTimeout = ref(null)
const exportingExcel = ref(false)
const analysisId = ref(null)
const detail = ref({})
const graphRef = ref(null)
const leftTab = ref('sql')
const manualComment = ref('')
const manualSubmitting = ref(false)
const detailDrawerOpen = ref(false)
const copilotDrawerOpen = ref(false)
const selectedGraphTable = ref('')
const selectedNodeProvenance = ref(null)

const selectedNodeLabel = computed(() => {
  if (!selectedGraphTable.value) return ''
  const node = resolveAnalysisNodeByTableName(detail.value?.nodes || [], selectedGraphTable.value)
  if (!node) return selectedGraphTable.value
  if (node.alias && node.alias !== node.tableName) {
    return `${node.tableName} (${node.alias})`
  }
  return node.tableName || selectedGraphTable.value
})

const sqlHighlightRange = computed(() => selectedNodeProvenance.value?.highlight || null)

const AI_MAX_INPUT_SQL_LENGTH_DEFAULT = 20000

const sqlStats = computed(() => {
  const sql = detail.value?.analysis?.originalSql || ''
  return {
    lineCount: sql ? sql.split('\n').length : 0,
    charCount: sql.length
  }
})

const aiMaxInputSqlLength = computed(() => {
  const raw = analysisStore.aiMaxInputSqlLength
  return Number.isFinite(raw) && raw > 0 ? raw : AI_MAX_INPUT_SQL_LENGTH_DEFAULT
})

const sqlExceedsAiLimit = computed(() => {
  return sqlStats.value.charCount > aiMaxInputSqlLength.value
})

/** CONFLICT 且待审：禁止查看血缘图谱 */
const reviewBlocked = computed(() => {
  const review = detail.value?.conflictReview
  const confidence = detail.value?.analysis?.confidence
  return confidence === 'CONFLICT' && review?.fixAction === 'PENDING'
})

/** 右侧展示冲突对比（待审或处于冲突审核 Tab） */
const showConflictRightPane = computed(() => {
  return reviewBlocked.value || leftTab.value === 'review'
})

/** 冲突模式下展示 Copilot 入口 */
const showCopilotEntry = computed(() => {
  return !!detail.value?.conflictReview && showConflictRightPane.value
})

/** 未出现在字段关系中的表（含基线），用于图谱提示 */
const unlinkedAnalysisTables = computed(() =>
  collectUnlinkedAnalysisTables(
    detail.value?.nodes || [],
    detail.value?.relations || [],
    detail.value?.ingestedTables || []
  )
)

watch(leftTab, (tab) => {
  if (reviewBlocked.value && tab !== 'review') {
    ElMessage.warning('存在解析冲突，请先完成审核后再查看其他内容')
    leftTab.value = 'review'
  }
})

async function reloadDetail() {
  try {
    const res = await getAnalysisDetail(route.params.id)
    detail.value = res || {}
    if (reviewBlocked.value) {
      leftTab.value = 'review'
    }
  } catch (e) {
    console.error('[reloadDetail] 刷新失败:', e)
  }
}

async function submitManualResolve(resolution) {
  const id = detail.value?.conflictReview?.id
  if (!id) return
  manualSubmitting.value = true
  try {
    await manualResolveConflict(id, {
      resolution,
      comment: manualComment.value || undefined
    })
    ElMessage.success('审核已提交')
    manualComment.value = ''
    await reloadDetail()
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  } finally {
    manualSubmitting.value = false
  }
}

function rowStatementLabel(row) {
  if (row?.statementIndex != null && row.statementIndex >= 0) {
    return `语句 #${row.statementIndex + 1}`
  }
  const view = buildNodeSqlProvenanceView(row, detail.value?.analysis?.originalSql || '')
  return view?.statementLabel || ''
}

function focusNodeInSql(row) {
  if (!row) return
  const tableName = row.tableName || row.alias
  if (tableName) handleGraphNodeClick(tableName)
}

function handleGraphNodeClick(tableName) {
  if (!tableName || reviewBlocked.value) return
  selectedGraphTable.value = tableName
  const node = resolveAnalysisNodeByTableName(detail.value?.nodes || [], tableName)
  selectedNodeProvenance.value = buildNodeSqlProvenanceView(
    node,
    detail.value?.analysis?.originalSql || ''
  )
  detailDrawerOpen.value = true
  leftTab.value = 'sql'
}

function downloadSqlFile() {
  const sql = detail.value?.analysis?.originalSql || ''
  if (!sql) {
    ElMessage.warning('无 SQL 可下载')
    return
  }
  const blob = new Blob([sql], { type: 'text/plain;charset=utf-8' })
  saveAs(blob, `analysis-${analysisId.value}.sql`)
  ElMessage.success('SQL 文件已下载')
}

function relationTagType(type) {
  const types = { select: '', join: 'warning', where: 'danger', insert: 'success', update: 'danger', delete: 'danger', expression: 'info' }
  return types[type] || 'info'
}

function handleRefreshGraph() {
  graphRef.value?.renderGraph()
}

function handleFitGraph() {
  graphRef.value?.fitGraph()
}

function handleExportCommand(command) {
  if (command === 'excel') {
    handleExportExcel()
  } else if (command === 'graph-png') {
    handleExportGraph('png')
  } else if (command === 'graph-jpeg') {
    handleExportGraph('jpeg')
  } else if (command === 'graph-svg') {
    handleExportGraph('svg')
  }
}

async function handleExportGraph(format) {
  const id = route.params.id
  const ext = format === 'jpeg' ? 'jpg' : format
  try {
    await graphRef.value?.exportGraph({
      format,
      filename: `sql-lineage-${id}.${ext}`
    })
    const labels = { png: 'PNG', jpeg: 'JPEG', svg: 'SVG' }
    ElMessage.success(`${labels[format] || format.toUpperCase()} 图谱已导出`)
  } catch (e) {
    ElMessage.error('导出图谱失败: ' + (e.message || '未知错误'))
  }
}

/** 将审计报告 workbook 的 Sheet 合并到主 workbook */
async function mergeAuditSheets(workbook) {
  const response = await exportAuditReport(route.params.id)
  const auditWorkbook = new ExcelJS.Workbook()
  await auditWorkbook.xlsx.load(response.data)
  for (const sheet of auditWorkbook.worksheets) {
    const targetSheet = workbook.addWorksheet(`审计-${sheet.name}`)
    sheet.eachRow({ includeEmpty: true }, (row, rowNumber) => {
      const targetRow = targetSheet.getRow(rowNumber)
      row.eachCell({ includeEmpty: true }, (cell, colNumber) => {
        const targetCell = targetRow.getCell(colNumber)
        targetCell.value = cell.value
        if (cell.numFmt) {
          targetCell.numFmt = cell.numFmt
        }
      })
      targetRow.commit()
    })
  }
}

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
    applyUrlExcelCell(graphSheet.getCell('B2'), graphUrl)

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
        tableName: sanitizeExcelCellValue(n.tableName),
        alias: sanitizeExcelCellValue(n.alias || ''),
        nodeType: sanitizeExcelCellValue(n.nodeType),
        columns: sanitizeExcelCellValue(n.columns || '')
      })
    })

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
        sourceTable: sanitizeExcelCellValue(r.sourceTable),
        sourceColumn: sanitizeExcelCellValue(r.sourceColumn || ''),
        targetTable: sanitizeExcelCellValue(r.targetTable),
        targetColumn: sanitizeExcelCellValue(r.targetColumn || ''),
        relationType: sanitizeExcelCellValue(r.relationType || ''),
        confidence: sanitizeExcelCellValue(confidenceLabel(r.confidence))
      })
    })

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

    metaSheet.addRow(['分析 ID', sanitizeExcelCellValue(analysis.id || '-')])
    metaSheet.addRow(['SQL 行数', sqlLines])
    metaSheet.addRow(['SQL 字符数', sqlCharCount])
    metaSheet.addRow(['源表数量', sourceNodes.length])
    metaSheet.addRow(['目标表数量', targetNodes.length])
    metaSheet.addRow(['表节点总数', tableNodes.length])
    metaSheet.addRow(['字段关系数量', lineageRelations.length])
    metaSheet.addRow(['整体置信度', sanitizeExcelCellValue(confidenceLabel(analysis.confidence))])
    metaSheet.addRow(['分析时间', sanitizeExcelCellValue(formatTime(analysis.createdAt))])
    metaSheet.addRow(['摘要', sanitizeExcelCellValue(analysis.summary || '-')])

    for (let i = 2; i <= metaSheet.rowCount; i++) {
      metaSheet.getRow(i).getCell(2).alignment = { wrapText: true, vertical: 'top' }
    }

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
            columnName: sanitizeExcelCellValue(col),
            table: sanitizeExcelCellValue(n.tableName),
            nodeType: sanitizeExcelCellValue(n.nodeType),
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
            columnName: sanitizeExcelCellValue(col.trim()),
            table: sanitizeExcelCellValue(tbl),
            nodeType: '',
            relationType: sanitizeExcelCellValue(r.relationType || '')
          })
        }
      })
    })

    const sqlSheet = workbook.addWorksheet('SQL 语句', {
      properties: { tabColor: { argb: 'FF1565C0' } }
    })

    sqlSheet.getCell('A1').value = '字段'
    sqlSheet.getCell('B1').value = '内容'
    sqlSheet.getRow(1).font = { bold: true }
    sqlSheet.getColumn('A').width = 14
    sqlSheet.getColumn('B').width = 80

    const sqlRow = sqlSheet.addRow(['原始 SQL', analysis.originalSql || ''])
    applySafeExcelCell(sqlRow.getCell(2), analysis.originalSql || '')
    const summaryRow = sqlSheet.addRow(['摘要', analysis.summary || ''])
    applySafeExcelCell(summaryRow.getCell(2), analysis.summary || '')
    const timeRow = sqlSheet.addRow(['分析时间', formatTime(analysis.createdAt) || ''])
    applySafeExcelCell(timeRow.getCell(2), formatTime(analysis.createdAt) || '')

    sqlSheet.getCell('B2').alignment = { wrapText: true, vertical: 'top' }
    sqlSheet.getRow(2).height = 200

    await mergeAuditSheets(workbook)

    const buffer = await workbook.xlsx.writeBuffer()
    saveAs(new Blob([buffer]), `sql-lineage-${route.params.id}.xlsx`)
    ElMessage.success('Excel 已导出（含审计报告 Sheet）')
  } catch (e) {
    console.error('导出 Excel 失败', e)
    ElMessage.error('导出失败: ' + (e.message || '未知错误'))
  } finally {
    exportingExcel.value = false
  }
}

onMounted(async () => {
  if (!analysisStore.configLoaded) {
    await analysisStore.loadSystemConfig()
  }
  analysisId.value = Number(route.params.id)
  loadingTimeout.value = setTimeout(() => {
    loading.value = false
    ElMessage.warning('请求超时，请检查后端服务是否正常运行')
  }, 15000)

  try {
    const res = await getAnalysisDetail(route.params.id)
    detail.value = res || {}
    if (reviewBlocked.value) {
      leftTab.value = 'review'
    }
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
.detail-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  gap: var(--card-gap, 16px);
}

.detail-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
  flex-wrap: wrap;
}

.detail-main {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.detail-graph-main,
.detail-conflict-main {
  flex: 1;
  min-height: 0;
  padding: 12px !important;
}

.graph-card-wrap {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.detail-drawer-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.left-tabs {
  flex-shrink: 0;
}

.left-tabs :deep(.el-radio-button__inner) {
  padding: 6px 10px;
  font-size: 12px;
}

.left-tab-content {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.left-tab-pane {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.left-tab-pane--schema {
  padding: 0;
}

.detail-right-conflict__split {
  flex: 1;
  min-height: 0;
  height: 100%;
}

.detail-right-conflict__bottom {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 0;
}

.detail-right-conflict__ai-panel {
  flex: 1;
  min-height: 0;
}

.detail-review-footer {
  flex-shrink: 0;
  padding: 10px 12px 8px;
  border-top: 1px solid var(--el-border-color-lighter);
  background: var(--el-bg-color);
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.detail-review-footer :deep(.el-textarea) {
  width: 100%;
}

.sql-provenance-alert {
  margin-bottom: 8px;
}

.sql-provenance-snippet {
  margin: 0;
  font-size: 12px;
  line-height: 1.5;
  color: #606266;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  word-break: break-all;
}

.sql-provenance-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: #909399;
}

.detail-review-footer__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.graph-header__summary {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  min-width: 0;
  flex: 1;
}

.graph-summary-inline {
  font-size: 12px;
  font-weight: normal;
  color: var(--el-text-color-secondary);
  max-width: 360px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.graph-meta-inline {
  font-size: 12px;
  font-weight: normal;
  color: var(--el-text-color-secondary);
  white-space: nowrap;
}

.sql-stats-bar {
  flex-shrink: 0;
  margin-bottom: 8px;
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
}

.sql-stats-text {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.sql-limit-alert {
  margin: 0;
  flex-basis: 100%;
}

.detail-right-split {
  height: 100%;
  min-height: 0;
}

.graph-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  flex-shrink: 0;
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
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.graph-unlinked-alert {
  flex-shrink: 0;
}

.left-tab-pane :deep(.sql-codemirror) {
  height: 100%;
  min-height: 0;
}

.left-tab-pane :deep(.sql-codemirror__host) {
  flex: 1;
  min-height: 120px;
}
</style>
