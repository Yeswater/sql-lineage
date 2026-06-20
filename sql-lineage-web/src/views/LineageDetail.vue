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
      <el-row :gutter="16">
      <!-- Left: SQL & Summary -->
      <el-col :span="24" :lg="8">
        <el-card shadow="never" style="margin-bottom: 16px">
          <template #header>
            <div style="display: flex; align-items: center; justify-content: space-between">
              <strong>SQL 语句</strong>
              <el-button size="small" @click="copySql">复制 SQL</el-button>
            </div>
          </template>
          <pre class="sql-code">{{ detail.analysis?.originalSql }}</pre>
        </el-card>

        <el-card shadow="never" style="margin-bottom: 16px">
          <template #header><strong>摘要</strong></template>
          <p>{{ detail.analysis?.summary || '无摘要' }}</p>
          <p style="font-size: 12px; color: #999">
            分析时间：{{ formatTime(detail.analysis?.createdAt) }}
          </p>
        </el-card>

        <el-card shadow="never" style="margin-bottom: 16px">
          <template #header>
            <strong>表节点 ({{ detail.nodes?.length || 0 }})</strong>
          </template>
          <el-table :data="detail.nodes || []" size="small" stripe>
            <el-table-column prop="tableName" label="表名" />
            <el-table-column prop="alias" label="别名" width="80" />
            <el-table-column prop="nodeType" label="类型" width="80">
              <template #default="{ row }">
                <el-tag :type="row.nodeType === 'source' ? '' : 'success'" size="small">
                  {{ row.nodeType }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="置信度" width="100">
              <template #default="{ row }">
                <el-tag v-if="row.confidence" :color="confidenceColor(row.confidence)" size="small" style="color:#fff">
                  {{ confidenceLabel(row.confidence) }}
                </el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column prop="columns" label="列" min-width="120" show-overflow-tooltip />
          </el-table>
        </el-card>

        <el-card shadow="never">
          <template #header>
            <strong>字段关系 ({{ detail.relations?.length || 0 }})</strong>
          </template>
          <el-table :data="detail.relations || []" size="small" stripe>
            <el-table-column prop="sourceTable" label="源表" width="120" />
            <el-table-column prop="sourceColumn" label="源列" width="100" />
            <el-table-column label="" width="30">
              <template #default><el-icon><Right /></el-icon></template>
            </el-table-column>
            <el-table-column prop="targetTable" label="目标表" width="120" />
            <el-table-column prop="targetColumn" label="目标列" width="100" />
            <el-table-column prop="relationType" label="类型" width="80">
              <template #default="{ row }">
                <el-tag :type="relationTagType(row.relationType)" size="small">
                  {{ row.relationType }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="置信度" width="120">
              <template #default="{ row }">
                <span v-if="row.confidence">{{ confidenceLabel(row.confidence) }}</span>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column prop="parseSource" label="来源" width="100">
              <template #default="{ row }">{{ parseSourceLabel(row.parseSource) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <!-- Right: Graph -->
      <el-col :span="24" :lg="16">
        <el-card shadow="never">
          <template #header>
            <div style="display: flex; align-items: center; justify-content: space-between">
              <strong>血缘图谱</strong>
              <div style="display: flex; align-items: center; gap: 8px">
                <el-tag size="small" style="margin-right: 4px">🔵 源表</el-tag>
                <el-tag type="success" size="small">🟢 目标表</el-tag>
                <el-tag type="warning" size="small" v-if="(detail.ingestedTables || []).length">🟣 基线表</el-tag>
                <el-divider direction="vertical" />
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
          <LineageGraphG6
            ref="graphRef"
            :nodes="detail.nodes || []"
            :relations="detail.relations || []"
            :baseline-nodes="detail.ingestedTables || []"
            :height="graphHeight"
          />
        </el-card>
      </el-col>
    </el-row>
    <SchemaSuggestionDialog v-model="showSchemaDialog" :analysis-id="analysisId" />
    </div>
  </PageShell>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { Right, Picture, Download, Document, DataAnalysis } from '@element-plus/icons-vue'
import PageShell from '../components/layout/PageShell.vue'
import { getAnalysisDetail, exportAuditReport } from '../api/lineage'
import LineageGraphG6 from '../components/lineage/LineageGraphG6.vue'
import SchemaSuggestionDialog from '../components/SchemaSuggestionDialog.vue'
import { ElMessage } from 'element-plus'
import ExcelJS from 'exceljs'
import { saveAs } from 'file-saver'
import { confidenceColor, confidenceLabel, formatTime, parseSourceLabel } from '../shared/utils'

const route = useRoute()
const loading = ref(true)
const loadingTimeout = ref(null)
const exportingExcel = ref(false)
const exportingAudit = ref(false)
const analysisId = ref(null)
const detail = ref({})
const graphRef = ref(null)
const showSchemaDialog = ref(false)
const graphHeight = ref(560)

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

    // ---------- Sheet 1: 嵌入血缘图谱 PNG ----------
    const imageSheet = workbook.addWorksheet('血缘图谱', {
      properties: { tabColor: { argb: 'FF1565C0' } }
    })

    try {
      const pngBlob = await graphRef.value.exportAsImageBlob()
      const imageId = workbook.addImage({
        buffer: await pngBlob.arrayBuffer(),
        extension: 'png'
      })
      imageSheet.addImage(imageId, {
        tl: { col: 0, row: 0 },
        ext: { width: 800, height: 500 }
      })
    } catch {
      imageSheet.addRow(['图谱未渲染或无数据'])
    }
    imageSheet.getColumn('A').width = 60
    imageSheet.getRow(1).height = 20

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
    // 表头样式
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

    // 元信息所有单元格自动换行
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

    // 从节点 columns 提取：各表的列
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

    // 从关系 sourceColumn / targetColumn 提取补充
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

    // 按列名排序（保护 rowCount 为 1 时 getRows 返回 null）
    const colRowCount = Math.max(0, colSheet.rowCount - 1)
    if (colRowCount > 0) {
      const colRows = (colSheet.getRows(2, colRowCount) || []).filter(Boolean)
      colRows.sort((a, b) => {
        const ca = (a.getCell(1).value || '').toString()
        const cb = (b.getCell(1).value || '').toString()
        return ca.localeCompare(cb)
      })
      // 重写排序后的内容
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

    // ---------- 写入文件 ----------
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
  // 超时保护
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
  overflow-y: auto;
}

.sql-code {
  font-family: 'SF Mono', Monaco, 'Courier New', monospace;
  font-size: 12px;
  background: var(--el-fill-color, #f5f5f5);
  padding: 12px;
  border-radius: 6px;
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 400px;
  overflow: auto;
  line-height: 1.6;
}
</style>
