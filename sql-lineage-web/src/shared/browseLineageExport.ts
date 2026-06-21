/**
 * 血缘浏览结果导出：图谱访问链接 + 上下游列表（Excel）
 */

import ExcelJS from 'exceljs'
import { applySafeExcelCell, applyUrlExcelCell, sanitizeExcelCellValue } from './excelSafeCell'
import type { BrowseListRow } from './browseLineageFilters'
import { browseDirectionLabel } from './browseLineageFilters'

export interface BrowseExportMeta {
  objectPath: string
  direction: string
  depth: number
  graphTabLabel: string
  /** 在线图谱访问链接 */
  graphUrl?: string
}

/** 导出 Excel：图谱链接 + 上下游列表 + 列级关系（如有） */
export async function exportBrowseLineageWorkbook(options: {
  listRows: BrowseListRow[]
  columnRelations?: Array<Record<string, string>>
  meta: BrowseExportMeta
  fileName?: string
}): Promise<void> {
  const workbook = new ExcelJS.Workbook()
  workbook.creator = 'SQL Lineage Analyzer'
  workbook.created = new Date()

  const infoSheet = workbook.addWorksheet('导出信息', {
    properties: { tabColor: { argb: 'FF607D8B' } }
  })
  infoSheet.columns = [
    { header: '项', key: 'key', width: 18 },
    { header: '值', key: 'value', width: 48 }
  ]
  infoSheet.addRow({ key: '当前对象', value: options.meta.objectPath })
  infoSheet.addRow({ key: '视图模式', value: browseDirectionLabel(options.meta.direction) })
  infoSheet.addRow({ key: '分析深度', value: String(options.meta.depth) })
  infoSheet.addRow({ key: '图谱类型', value: options.meta.graphTabLabel })
  infoSheet.addRow({ key: '导出时间', value: new Date().toLocaleString('zh-CN') })
  infoSheet.getRow(1).font = { bold: true }

  const graphSheet = workbook.addWorksheet('血缘图谱', {
    properties: { tabColor: { argb: 'FF1565C0' } }
  })
  graphSheet.columns = [
    { header: '说明', key: 'desc', width: 24 },
    { header: '访问链接', key: 'url', width: 72 }
  ]
  graphSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
  graphSheet.getRow(1).fill = {
    type: 'pattern',
    pattern: 'solid',
    fgColor: { argb: 'FF1565C0' }
  }
  const graphUrl = options.meta.graphUrl || ''
  graphSheet.addRow({
    desc: '在线血缘图谱（浏览器打开）',
    url: graphUrl || '（当前环境无法生成链接）'
  })
  if (graphUrl) {
    applyUrlExcelCell(graphSheet.getCell('B2'), graphUrl)
  }

  const listSheet = workbook.addWorksheet('上下游列表', {
    properties: { tabColor: { argb: 'FF2E7D32' } }
  })
  listSheet.columns = [
    { header: '方向', key: 'directionText', width: 12 },
    { header: '表名', key: 'tableName', width: 36 },
    { header: '距离', key: 'depth', width: 10 },
    { header: '关系类型', key: 'relationType', width: 18 }
  ]
  listSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
  listSheet.getRow(1).fill = {
    type: 'pattern',
    pattern: 'solid',
    fgColor: { argb: 'FF2E7D32' }
  }
  options.listRows.forEach(row => {
    listSheet.addRow({
      directionText: sanitizeExcelCellValue(row.directionText),
      tableName: sanitizeExcelCellValue(row.tableName),
      depth: row.depth,
      relationType: sanitizeExcelCellValue(row.relationType)
    })
  })

  if (options.columnRelations?.length) {
    const colSheet = workbook.addWorksheet('列级关系', {
      properties: { tabColor: { argb: 'FFE65100' } }
    })
    colSheet.columns = [
      { header: '源表', key: 'sourceTable', width: 24 },
      { header: '源列', key: 'sourceColumn', width: 16 },
      { header: '目标表', key: 'targetTable', width: 24 },
      { header: '目标列', key: 'targetColumn', width: 16 },
      { header: '关系类型', key: 'relationType', width: 14 }
    ]
    colSheet.getRow(1).font = { bold: true, color: { argb: 'FFFFFFFF' } }
    colSheet.getRow(1).fill = {
      type: 'pattern',
      pattern: 'solid',
      fgColor: { argb: 'FFE65100' }
    }
    options.columnRelations.forEach(row => {
      colSheet.addRow({
        sourceTable: sanitizeExcelCellValue(row.sourceTable),
        sourceColumn: sanitizeExcelCellValue(row.sourceColumn),
        targetTable: sanitizeExcelCellValue(row.targetTable),
        targetColumn: sanitizeExcelCellValue(row.targetColumn),
        relationType: sanitizeExcelCellValue(row.relationType)
      })
    })
  }

  const safeName = (options.meta.objectPath || 'lineage-browse')
    .replace(/[^\w\u4e00-\u9fa5.-]+/g, '_')
    .slice(0, 60)
  const fileName = options.fileName || `血缘浏览_${safeName}_${Date.now()}.xlsx`

  const buffer = await workbook.xlsx.writeBuffer()
  const blob = new Blob([buffer], {
    type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
  })
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = fileName
  anchor.click()
  URL.revokeObjectURL(url)
}

/** 构建血缘浏览页图谱访问链接 */
export function buildBrowseGraphUrl(options: {
  tableName?: string
  columnName?: string
  tab?: 'table-graph' | 'column-graph'
}): string {
  if (typeof window === 'undefined') return ''
  const params = new URLSearchParams()
  if (options.tableName) params.set('table', options.tableName)
  if (options.columnName) params.set('column', options.columnName)
  if (options.tab) params.set('tab', options.tab)
  const qs = params.toString()
  return `${window.location.origin}/data-browser${qs ? `?${qs}` : ''}`
}
