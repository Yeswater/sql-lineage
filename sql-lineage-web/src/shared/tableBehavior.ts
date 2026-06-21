/** 表格页面标识 */
export const TablePageKey = {
  LINEAGE: 'lineage',
  ERROR_LOG: 'error_log',
  SYSTEM_USER: 'system_user'
} as const

export type TablePageKey = (typeof TablePageKey)[keyof typeof TablePageKey]

/** 列展示格式 */
export const TableColumnFormat = {
  TEXT: 'text',
  DATETIME: 'datetime',
  ENUM: 'enum',
  TAG: 'tag'
} as const

export type TableColumnFormat = (typeof TableColumnFormat)[keyof typeof TableColumnFormat]

/** 枚举列展示语言 */
export const EnumDisplayMode = {
  ZH: 'zh',
  EN: 'en',
  BOTH: 'both'
} as const

export type EnumDisplayMode = (typeof EnumDisplayMode)[keyof typeof EnumDisplayMode]

/** 搜索框触发方式 */
export const TableSearchMode = {
  ENTER: 'enter',
  CHANGE: 'change',
  BOTH: 'both'
} as const

export type TableSearchMode = (typeof TableSearchMode)[keyof typeof TableSearchMode]

/** 单列配置 */
export interface TableColumnBehavior {
  /** 列键 */
  key: string
  /** 列标题 */
  label: string
  /** 是否展示 */
  visible: boolean
  /** 列宽（px） */
  width?: number
  /** 最小列宽 */
  minWidth?: number
  /** 展示格式 */
  format: TableColumnFormat
  /** 枚举列中英文 */
  enumDisplay: EnumDisplayMode
}

/** 单页表格行为配置 */
export interface TablePageBehavior {
  /** 页面键 */
  pageKey: TablePageKey
  /** 表格高度模式：fill 填满容器 / fixed 固定像素 */
  tableHeightMode: 'fill' | 'fixed'
  /** 固定高度 px */
  tableHeight?: number
  /** 表格宽度模式 */
  tableWidthMode: 'full' | 'content' | 'fixed'
  /** 固定宽度 px */
  tableWidth?: number
  /** 搜索框行为 */
  searchMode: TableSearchMode
  /** 列配置（顺序即展示顺序） */
  columns: TableColumnBehavior[]
}

/** 全站表格行为配置根对象 */
export interface TableBehaviorConfigRoot {
  version: number
  pages: Record<string, TablePageBehavior>
}

/** 系统配置键 */
export const UI_TABLE_BEHAVIOR_CONFIG_KEY = 'ui_table_behavior'

const lineageColumns: TableColumnBehavior[] = [
  { key: 'index', label: '序号', visible: true, width: 60, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
  { key: 'sqlType', label: '类型', visible: true, width: 76, format: TableColumnFormat.ENUM, enumDisplay: EnumDisplayMode.BOTH },
  { key: 'confidence', label: '置信度', visible: true, width: 96, format: TableColumnFormat.TAG, enumDisplay: EnumDisplayMode.BOTH },
  { key: 'parseSource', label: '解析来源', visible: true, width: 90, format: TableColumnFormat.ENUM, enumDisplay: EnumDisplayMode.BOTH },
  { key: 'conflict', label: '冲突信息', visible: true, width: 120, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
  { key: 'auditStatus', label: '审核状态', visible: true, width: 88, format: TableColumnFormat.TAG, enumDisplay: EnumDisplayMode.ZH },
  { key: 'taskId', label: '任务 ID', visible: true, width: 150, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
  { key: 'summary', label: '摘要', visible: true, minWidth: 220, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
  { key: 'createdAt', label: '时间', visible: true, width: 160, format: TableColumnFormat.DATETIME, enumDisplay: EnumDisplayMode.ZH },
  { key: 'actions', label: '操作', visible: true, width: 200, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH }
]

/** 默认表格行为配置 */
export function createDefaultTableBehaviorConfig(): TableBehaviorConfigRoot {
  return {
    version: 1,
    pages: {
      [TablePageKey.LINEAGE]: {
        pageKey: TablePageKey.LINEAGE,
        tableHeightMode: 'fill',
        tableWidthMode: 'full',
        searchMode: TableSearchMode.BOTH,
        columns: lineageColumns.map((col) => ({ ...col }))
      },
      [TablePageKey.ERROR_LOG]: {
        pageKey: TablePageKey.ERROR_LOG,
        tableHeightMode: 'fill',
        tableWidthMode: 'full',
        searchMode: TableSearchMode.CHANGE,
        columns: [
          { key: 'id', label: 'ID', visible: true, width: 60, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
          { key: 'taskId', label: '任务 ID', visible: true, width: 150, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
          { key: 'errorType', label: '错误类型', visible: true, width: 100, format: TableColumnFormat.TAG, enumDisplay: EnumDisplayMode.BOTH },
          { key: 'errorMessage', label: '错误信息', visible: true, minWidth: 200, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
          { key: 'status', label: '状态', visible: true, width: 88, format: TableColumnFormat.TAG, enumDisplay: EnumDisplayMode.BOTH },
          { key: 'createdAt', label: '发生时间', visible: true, width: 160, format: TableColumnFormat.DATETIME, enumDisplay: EnumDisplayMode.ZH },
          { key: 'actions', label: '操作', visible: true, width: 220, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH }
        ]
      },
      [TablePageKey.SYSTEM_USER]: {
        pageKey: TablePageKey.SYSTEM_USER,
        tableHeightMode: 'fill',
        tableWidthMode: 'full',
        searchMode: TableSearchMode.ENTER,
        columns: [
          { key: 'userName', label: '用户名', visible: true, minWidth: 120, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
          { key: 'nickName', label: '昵称', visible: true, minWidth: 120, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH },
          { key: 'status', label: '状态', visible: true, width: 88, format: TableColumnFormat.TAG, enumDisplay: EnumDisplayMode.ZH },
          { key: 'createdAt', label: '创建时间', visible: true, width: 160, format: TableColumnFormat.DATETIME, enumDisplay: EnumDisplayMode.ZH },
          { key: 'actions', label: '操作', visible: true, width: 200, format: TableColumnFormat.TEXT, enumDisplay: EnumDisplayMode.ZH }
        ]
      }
    }
  }
}

/**
 * 解析系统配置 JSON
 *
 * @param raw 配置字符串
 */
export function parseTableBehaviorConfig(raw: string | null | undefined): TableBehaviorConfigRoot {
  const defaults = createDefaultTableBehaviorConfig()
  if (!raw?.trim()) {
    return defaults
  }
  try {
    const parsed = JSON.parse(raw) as TableBehaviorConfigRoot
    if (!parsed?.pages || typeof parsed.pages !== 'object') {
      return defaults
    }
    return {
      version: parsed.version || 1,
      pages: { ...defaults.pages, ...parsed.pages }
    }
  } catch {
    return defaults
  }
}

/**
 * 获取单页表格配置
 *
 * @param root 根配置
 * @param pageKey 页面键
 */
export function getTablePageBehavior(
  root: TableBehaviorConfigRoot,
  pageKey: TablePageKey
): TablePageBehavior {
  return root.pages[pageKey] || createDefaultTableBehaviorConfig().pages[pageKey]
}

/** 表格页选项（管理页下拉） */
export const TABLE_PAGE_OPTIONS = [
  { value: TablePageKey.LINEAGE, label: '血缘分析' },
  { value: TablePageKey.ERROR_LOG, label: '错误日志' },
  { value: TablePageKey.SYSTEM_USER, label: '用户管理' }
] as const

/** 列格式选项 */
export const TABLE_COLUMN_FORMAT_OPTIONS = [
  { value: TableColumnFormat.TEXT, label: '文本' },
  { value: TableColumnFormat.DATETIME, label: '日期时间' },
  { value: TableColumnFormat.ENUM, label: '枚举' },
  { value: TableColumnFormat.TAG, label: '标签' }
] as const

/** 枚举展示选项 */
export const ENUM_DISPLAY_OPTIONS = [
  { value: EnumDisplayMode.ZH, label: '中文' },
  { value: EnumDisplayMode.EN, label: '英文' },
  { value: EnumDisplayMode.BOTH, label: '中英对照' }
] as const

/** 搜索行为选项 */
export const TABLE_SEARCH_MODE_OPTIONS = [
  { value: TableSearchMode.ENTER, label: '回车触发' },
  { value: TableSearchMode.CHANGE, label: '变更即搜' },
  { value: TableSearchMode.BOTH, label: '回车 + 变更' }
] as const
