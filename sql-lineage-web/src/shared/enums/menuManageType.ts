/** 菜单类型（与后端 MenuTypeEnum 对齐，菜单管理仅维护 M/C） */
export const MenuManageType = {
  /** 目录 */
  DIRECTORY: 'M',
  /** 菜单 */
  MENU: 'C'
} as const

export type MenuManageType = (typeof MenuManageType)[keyof typeof MenuManageType]

/** 菜单管理类型筛选项 */
export const MENU_MANAGE_TYPE_OPTIONS = [
  { label: '目录', value: MenuManageType.DIRECTORY },
  { label: '菜单', value: MenuManageType.MENU }
] as const
