/** 表格文本对齐方式 */
export const TableTextAlign = {
  LEFT: 'LEFT',
  CENTER: 'CENTER',
  RIGHT: 'RIGHT'
} as const

export type TableTextAlign = (typeof TableTextAlign)[keyof typeof TableTextAlign]

/** 表头默认居中 */
export const TABLE_HEADER_ALIGN_DEFAULT: TableTextAlign = TableTextAlign.CENTER

/** 表体默认居左 */
export const TABLE_BODY_ALIGN_DEFAULT: TableTextAlign = TableTextAlign.LEFT

/** 设置页选项 */
export const TABLE_TEXT_ALIGN_OPTIONS: ReadonlyArray<{ value: TableTextAlign; label: string }> = [
  { value: TableTextAlign.LEFT, label: '居左' },
  { value: TableTextAlign.CENTER, label: '居中' },
  { value: TableTextAlign.RIGHT, label: '居右' }
]

/**
 * 解析系统配置中的对齐值
 *
 * @param raw 配置原始值
 * @param fallback 非法时回退
 */
export function parseTableTextAlign(
  raw: string | null | undefined,
  fallback: TableTextAlign
): TableTextAlign {
  if (raw && (Object.values(TableTextAlign) as string[]).includes(raw)) {
    return raw as TableTextAlign
  }
  return fallback
}

/** 转为 CSS text-align 关键字 */
export function tableTextAlignToCss(value: TableTextAlign): string {
  return value.toLowerCase()
}

/**
 * 将表格对齐设置应用到 document 根节点 CSS 变量
 */
export function applyTableAlignSettings(
  headerAlign: TableTextAlign,
  bodyAlign: TableTextAlign
): void {
  const root = document.documentElement
  root.style.setProperty('--table-header-text-align', tableTextAlignToCss(headerAlign))
  root.style.setProperty('--table-body-text-align', tableTextAlignToCss(bodyAlign))
}
