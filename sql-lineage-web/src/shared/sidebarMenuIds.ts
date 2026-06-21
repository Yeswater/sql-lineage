/** 侧栏设置相关分组菜单 ID（与 sys_menu 对齐） */
export const SidebarMenuId = {
  /** AI 平台目录 */
  AI_PLATFORM_GROUP: 242,
  /** 个人偏好目录 */
  PERSONAL_GROUP: 221,
  /** 系统管理目录 */
  ADMIN_GROUP: 30,
  /** 权限管理 Hub */
  PERMISSION_HUB: 243
} as const

/** 设置中心静态路由前缀 */
export const SETTINGS_ROUTE_BASE = '/settings'

/** 挂于根级、路由仍走 /settings/* 的分组 ID */
export const SETTINGS_ROOT_GROUP_IDS = new Set<number>([
  SidebarMenuId.AI_PLATFORM_GROUP,
  SidebarMenuId.PERSONAL_GROUP,
  SidebarMenuId.ADMIN_GROUP
])

/** 菜单管理页默认分页大小 */
export const MENU_MANAGE_PAGE_SIZE = 100
