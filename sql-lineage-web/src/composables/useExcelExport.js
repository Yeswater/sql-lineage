import { ref } from 'vue'
import { confidenceLabel } from '../shared/utils'

/**
 * Excel/导出相关 composable
 * 提供导出 SVG / Excel / 审计报告的能力
 */
export function useExcelExport() {
  const exporting = ref(false)

  /**
   * 导出 SVG 图谱
   */
  async function exportSvg(graphEl) {
    if (!graphEl?.value) return
    exporting.value = true
    try {
      if (typeof graphEl.value.exportSvg === 'function') {
        return await graphEl.value.exportSvg()
      }
    } finally {
      exporting.value = false
    }
  }

  /**
   * 导出 Excel 文件
   */
  async function exportExcel(nodeData, relationData, fileName) {
    exporting.value = true
    try {
      const XLSX = await import('xlsx')
      const wb = XLSX.utils.book_new()
      const nodeSheet = buildNodeSheet(nodeData, XLSX)
      const relationSheet = buildRelationSheet(relationData, XLSX)
      XLSX.utils.book_append_sheet(wb, nodeSheet, '表节点')
      XLSX.utils.book_append_sheet(wb, relationSheet, '字段关系')
      XLSX.writeFile(wb, fileName || `血缘分析_${Date.now()}.xlsx`)
    } catch (e) {
      console.error('导出 Excel 失败', e)
    } finally {
      exporting.value = false
    }
  }

  /**
   * 导出审计报告
   */
  async function exportAuditReport(analysisId) {
    exporting.value = true
    try {
      const { default: api } = await import('../api/request')
      const response = await api.get(`/export/audit/${analysisId}`, { responseType: 'blob' })
      const blob = new Blob([response], { type: 'application/pdf' })
      const url = URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `审计报告_${analysisId}.pdf`
      a.click()
      URL.revokeObjectURL(url)
    } finally {
      exporting.value = false
    }
  }

  function buildNodeSheet(nodes, XLSX) {
    const header = [['表名', '数据源', '行数', '列数']]
    const rows = (nodes || []).map(n => [n.name, n.source, n.rowCount, n.columnCount])
    return XLSX.utils.aoa_to_sheet([...header, ...rows])
  }

  function buildRelationSheet(relations, XLSX) {
    const header = [['源表', '源字段', '目标表', '目标字段', '关系类型', '置信度']]
    const rows = (relations || []).map(r => [
      r.sourceTable, r.sourceColumn,
      r.targetTable, r.targetColumn,
      r.relationType, confidenceLabel(r.confidence)
    ])
    return XLSX.utils.aoa_to_sheet([...header, ...rows])
  }

  return { exporting, exportSvg, exportExcel, exportAuditReport }
}
