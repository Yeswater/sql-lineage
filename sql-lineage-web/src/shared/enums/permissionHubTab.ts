/** 权限管理 Hub 页内 Tab 标识 */
export const PermissionHubTab = {
  /** 角色与菜单授权 */
  ROLES: 'roles',
  /** 部门组织 */
  DEPTS: 'depts',
  /** 岗位 */
  POSTS: 'posts',
  /** 菜单 */
  MENUS: 'menus'
} as const

export type PermissionHubTab = (typeof PermissionHubTab)[keyof typeof PermissionHubTab]

/** Tab 默认项 */
export const PERMISSION_HUB_TAB_DEFAULT: PermissionHubTab = PermissionHubTab.ROLES

/** 全部 Tab 值集合（校验用） */
export const PERMISSION_HUB_TAB_VALUES = new Set<string>(Object.values(PermissionHubTab))

/** Tab 展示文案 */
export const PERMISSION_HUB_TAB_LABELS: Record<PermissionHubTab, string> = {
  [PermissionHubTab.ROLES]: '角色',
  [PermissionHubTab.DEPTS]: '部门',
  [PermissionHubTab.POSTS]: '岗位',
  [PermissionHubTab.MENUS]: '菜单'
}

/**
 * 从 URL query 解析 Tab
 *
 * @param raw query.tab 原始值
 */
export function parsePermissionHubTab(raw: unknown): PermissionHubTab {
  if (typeof raw === 'string' && PERMISSION_HUB_TAB_VALUES.has(raw)) {
    return raw as PermissionHubTab
  }
  return PERMISSION_HUB_TAB_DEFAULT
}

/**
 * 构建带 Tab 的 query 对象
 *
 * @param tab 目标 Tab
 */
export function buildPermissionHubTabQuery(tab: PermissionHubTab): { tab: PermissionHubTab } {
  return { tab }
}
