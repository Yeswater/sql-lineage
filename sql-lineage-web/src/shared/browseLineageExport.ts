/**
 * 血缘浏览结果导出：图谱 PNG + 上下游列表（Excel）
 */

import ExcelJS from 'exceljs'
import type { BrowseListRow } from './browseLineageFilters'
import { browseDirectionLabel } from './browseLineageFilters'

export interface BrowseExportMeta {
  objectPath: string
  direction: string
  depth: number
  graphTabLabel: string
}

/** 导出 Excel：嵌入图谱 PNG + 上下游列表 + 列级关系（如有） */
export async function exportBrowseLineageWorkbook(options: {
  pngBlob: Blob | null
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
  if (options.pngBlob) {
    const buffer = await options.pngBlob.arrayBuffer()
    const imageId = workbook.addImage({ buffer, extension: 'png' })
    graphSheet.addImage(imageId, {
      tl: { col: 0, row: 0 },
      ext: { width: 960, height: 540 }
    })
    graphSheet.getRow(1).height = 400
  } else {
    graphSheet.addRow(['图谱未渲染或无数据'])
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
  options.listRows.forEach(row => listSheet.addRow(row))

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
    options.columnRelations.forEach(row => colSheet.addRow(row))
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
