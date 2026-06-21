/** 数据权限范围（与后端 DataScopeEnum 对齐） */
export const DataScope = {
  /** 全部数据 */
  ALL: 'ALL',
  /** 自定义部门 */
  CUSTOM: 'CUSTOM',
  /** 本部门 */
  DEPT: 'DEPT',
  /** 本部门及子部门 */
  DEPT_AND_CHILD: 'DEPT_AND_CHILD',
  /** 仅本人 */
  SELF: 'SELF'
} as const

export type DataScope = (typeof DataScope)[keyof typeof DataScope]

/** 数据权限下拉选项 */
export const DATA_SCOPE_OPTIONS: { label: string; value: DataScope }[] = [
  { label: '全部数据', value: DataScope.ALL },
  { label: '自定义部门', value: DataScope.CUSTOM },
  { label: '本部门', value: DataScope.DEPT },
  { label: '本部门及子部门', value: DataScope.DEPT_AND_CHILD },
  { label: '仅本人', value: DataScope.SELF }
]
