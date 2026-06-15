<template>
  <el-main>
    <div style="margin-bottom: 16px; display: flex; gap: 12px">
      <el-button @click="$router.push('/')">
        <el-icon><ArrowLeft /></el-icon> 返回列表
      </el-button>
    </div>

    <el-row :gutter="16" v-loading="loading">
      <!-- Left: SQL & Summary -->
      <el-col :span="24" :lg="8">
        <el-card shadow="never" style="margin-bottom: 16px">
          <template #header><strong>SQL 语句</strong></template>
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
                <el-divider direction="vertical" />
                <el-button size="small" @click="handleExportSvg">
                  <el-icon><Picture /></el-icon> SVG
                </el-button>
                <el-button size="small" type="primary" :loading="exporting" @click="handleExportExcel">
                  <el-icon><Download /></el-icon> Excel
                </el-button>
              </div>
            </div>
          </template>
          <LineageGraph
            ref="graphRef"
            :nodes="detail.nodes || []"
            :relations="detail.relations || []"
            :height="700"
          />
        </el-card>
      </el-col>
    </el-row>
  </el-main>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, Right, Picture, Download } from '@element-plus/icons-vue'
import { getAnalysisDetail } from '../api/lineage'
import LineageGraph from '../components/LineageGraph.vue'
import { ElMessage } from 'element-plus'
import ExcelJS from 'exceljs'
import { saveAs } from 'file-saver'

const route = useRoute()
const loading = ref(true)
const exporting = ref(false)
const detail = ref({})
const graphRef = ref(null)

function formatTime(t) {
  return t ? new Date(t).toLocaleString('zh-CN') : '-'
}

function relationTagType(type) {
  const types = { select: '', join: 'warning', where: 'danger', insert: 'success', update: 'danger', delete: 'danger', expression: 'info' }
  return types[type] || 'info'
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

  exporting.value = true
  try {
    const workbook = new ExcelJS.Workbook()
    workbook.creator = 'SQL Lineage Analyzer'
    workbook.created = new Date()

    // ---------- Sheet 1: 嵌入血缘图谱 PNG ----------
    const imageSheet = workbook.addWorksheet('血缘图谱', {
      properties: { tabColor: { argb: 'FF1565C0' } }
    })

    const pngBlob = await graphRef.value.exportAsImageBlob()
    const imageId = workbook.addImage({
      buffer: await pngBlob.arrayBuffer(),
      extension: 'png'
    })
    imageSheet.addImage(imageId, {
      tl: { col: 0, row: 0 },
      ext: { width: 800, height: 500 }
    })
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
      { header: '关系类型', key: 'relationType', width: 14 }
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
        relationType: r.relationType || ''
      })
    })

    // ---------- Sheet 4: SQL 语句 ----------
    const sqlSheet = workbook.addWorksheet('SQL 语句', {
      properties: { tabColor: { argb: 'FF6A1B9A' } }
    })

    // SQL 标题行
    sqlSheet.getCell('A1').value = '字段'
    sqlSheet.getCell('B1').value = '内容'
    sqlSheet.getRow(1).font = { bold: true }
    sqlSheet.getColumn('A').width = 14
    sqlSheet.getColumn('B').width = 80

    sqlSheet.addRow(['原始 SQL', detail.value.analysis?.originalSql || ''])
    sqlSheet.addRow(['摘要', detail.value.analysis?.summary || ''])
    sqlSheet.addRow(['分析时间', formatTime(detail.value.analysis?.createdAt) || ''])

    // 设置 SQL 单元格自动换行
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
    exporting.value = false
  }
}

onMounted(async () => {
  try {
    const res = await getAnalysisDetail(route.params.id)
    detail.value = res.data || {}
  } catch (e) {
    ElMessage.error('加载分析详情失败')
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.sql-code {
  font-family: 'SF Mono', Monaco, 'Courier New', monospace;
  font-size: 12px;
  background: #f5f5f5;
  padding: 12px;
  border-radius: 6px;
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 400px;
  overflow: auto;
  line-height: 1.6;
}
</style>
