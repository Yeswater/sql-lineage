import type { RouteRecordRaw } from 'vue-router'
import type { MenuRouter } from '../api/auth'
import { HUB_PERSONAL_NAV, HUB_ADMIN_NAV, HUB_AI_PLATFORM_NAV } from '../shared/settingsHubNav'
import { SidebarMenuId, SETTINGS_ROUTE_BASE } from '../shared/sidebarMenuIds'
import ParentView from '../layout/ParentView.vue'

/** 视图组件懒加载映射 */
const viewModules = import.meta.glob('../views/**/*.vue')

/**
 * 按后端 component 路径加载 Vue 视图
 *
 * @param view 组件路径，如 dashboard/index
 */
export function loadView(view: string) {
  const normalized = view.replace(/^\//, '').replace(/\.vue$/, '')
  for (const path in viewModules) {
    const dir = path.split('views/')[1]?.replace(/\.vue$/, '')
    if (dir === normalized) {
      return viewModules[path]
    }
  }
  console.warn(`[permission] 未找到视图组件: ${view}`)
  return () => import('../views/Dashboard.vue')
}

/** 无 path 的目录节点：仅展开子路由，不生成 ParentView 壳层 */
function isFlattenDirectory(route: MenuRouter): boolean {
  const path = (route.path || '').trim()
  const isEmptyPath = path === '' || path === '/'
  return isEmptyPath && !route.component && (route.children?.length ?? 0) > 0
}

/**
 * 将后端 path 转为 MainLayout 子路由相对路径（禁止子级以 / 开头，否则 router-view 空白）
 *
 * @param path 后端菜单 path
 * @param parentPath 父级已归一化路径
 */
function normalizeMenuPath(path: string | undefined, parentPath: string): string {
  let segment = (path || '').trim()
  if (segment.startsWith('/')) {
    segment = segment.slice(1)
  }
  if (!segment) {
    return parentPath ? 'index' : 'dashboard'
  }
  return segment
}

/** 拼接重定向完整路径 */
function joinAbsolutePath(...segments: string[]): string {
  return '/' + segments.filter(Boolean).join('/').replace(/\/+/g, '/')
}

/**
 * 将后端路由菜单转换为 Vue Router 记录（注册在 MainLayout 下）
 *
 * @param routes 后端 getRouters 响应
 * @param parentPath 父级归一化路径
 */
export function filterAsyncRouter(routes: MenuRouter[], parentPath = ''): RouteRecordRaw[] {
  const result: RouteRecordRaw[] = []

  for (const route of routes) {
    if (route.hidden) {
      continue
    }

    if (isFlattenDirectory(route)) {
      result.push(...filterAsyncRouter(route.children || [], parentPath))
      continue
    }

    const path = normalizeMenuPath(route.path, parentPath)
    const record: RouteRecordRaw = {
      path,
      name: route.name,
      meta: {
        title: route.meta?.title,
        icon: route.meta?.icon,
        noCache: route.meta?.noCache,
        link: route.meta?.link
      },
      redirect: route.redirect || undefined
    }

    if (route.component) {
      record.component = loadView(route.component) as RouteRecordRaw['component']
    } else if (route.children?.length) {
      record.component = ParentView
    }

    if (route.children?.length) {
      record.children = filterAsyncRouter(route.children, path)
      if (!record.redirect && record.children[0]) {
        const first = record.children[0]
        record.redirect = joinAbsolutePath(path, first.path as string)
      }
    }

    result.push(record)
  }

  return result
}

/** 根据侧栏树菜单 ID 生成 el-menu 重绘 key（菜单增删后强制刷新） */
export function computeSidebarMenuKey(menus: MenuRouter[]): string {
  const ids: number[] = []

  function walk(nodes: MenuRouter[]) {
    for (const node of nodes) {
      if (node.id != null) {
        ids.push(node.id)
      }
      if (node.children?.length) {
        walk(node.children)
      }
    }
  }

  walk(menus)
  if (ids.length === 0) {
    return 'sidebar-empty'
  }
  return ids.sort((a, b) => a - b).join(',')
}

/** 侧边栏展示用菜单（仅 hidden / 静态路由前缀过滤，空目录仍保留） */
export function buildSidebarMenus(routes: MenuRouter[]): MenuRouter[] {
  return routes
    .filter((r) => !r.hidden)
    .filter((r) => !shouldSkipSidebarMenu(r.path))
    .map((r) => {
      const childNodes = r.children?.length ? buildSidebarMenus(r.children) : resolveSidebarChildren(r)
      return {
        ...r,
        children: childNodes
      }
    })
}

/** 无子节点时：目录/alwaysShow 保留空数组以渲染分组，其余为 undefined */
function resolveSidebarChildren(route: MenuRouter): MenuRouter[] | undefined {
  if (route.alwaysShow || route.menuType === 'M') {
    return []
  }
  return undefined
}

/** 侧栏鉴权上下文（设置中心子菜单过滤） */
export interface SidebarAuthContext {
  /** 是否管理员 */
  isAdmin: boolean
  /** 权限标识列表 */
  permissions: string[]
}

/** 设置中心 · AI 平台侧栏分组（根级） */
export function buildAiPlatformSidebarGroup(): MenuRouter {
  const items: MenuRouter[] = HUB_AI_PLATFORM_NAV.map((item, index) => ({
    id: 2420 + index,
    path: item.path.replace(/^\/settings\//, ''),
    menuType: 'C',
    meta: { title: item.title, icon: 'MagicStick' }
  }))

  return {
    id: SidebarMenuId.AI_PLATFORM_GROUP,
    path: '',
    menuType: 'M',
    alwaysShow: true,
    meta: { title: 'AI 平台', icon: 'MagicStick' },
    children: items
  }
}

/** 设置中心 · 个人偏好侧栏分组（根级，无「设置中心」壳层） */
export function buildPersonalSidebarGroup(): MenuRouter {
  const personalItems: MenuRouter[] = HUB_PERSONAL_NAV.map((item, index) => ({
    id: 2200 + index,
    path: item.path.replace(/^\/settings\//, ''),
    menuType: 'C',
    meta: { title: item.title, icon: 'Brush' }
  }))

  return {
    id: SidebarMenuId.PERSONAL_GROUP,
    path: '',
    menuType: 'M',
    alwaysShow: true,
    meta: { title: '个人偏好', icon: 'User' },
    children: personalItems
  }
}

/** 设置中心 · 系统管理侧栏分组（根级） */
export function buildAdminSidebarGroup(auth: SidebarAuthContext): MenuRouter | null {
  const adminItems: MenuRouter[] = HUB_ADMIN_NAV.filter((item) => {
    if (auth.isAdmin) {
      return true
    }
    if (!item.perm) {
      return true
    }
    return auth.permissions.includes(item.perm)
  }).map((item, index) => ({
    id: 2300 + index,
    path: item.path.replace(/^\/settings\//, ''),
    menuType: 'C',
    meta: { title: item.title, icon: 'Setting' }
  }))

  if (!adminItems.length) {
    return null
  }

  return {
    id: SidebarMenuId.ADMIN_GROUP,
    path: '',
    menuType: 'M',
    alwaysShow: true,
    meta: { title: '系统管理', icon: 'Tools' },
    children: adminItems
  }
}

/** @deprecated 使用 buildPersonalSidebarGroup + buildAdminSidebarGroup；保留兼容测试引用 */
export function buildSettingsSidebarTree(auth: SidebarAuthContext): MenuRouter {
  const adminGroup = buildAdminSidebarGroup(auth)
  const children: MenuRouter[] = [
    buildPersonalSidebarGroup(),
    buildAiPlatformSidebarGroup()
  ]
  if (adminGroup) {
    children.push(adminGroup)
  }
  return {
    id: 22,
    path: SETTINGS_ROUTE_BASE.replace(/^\//, ''),
    name: 'Settings',
    menuType: 'M',
    alwaysShow: true,
    meta: { title: '设置中心', icon: 'Setting' },
    children
  }
}

/** 收集侧栏所有子菜单 index，用于 default-openeds */
export function collectDefaultOpeneds(menus: MenuRouter[]): string[] {
  const result: string[] = []

  function walk(nodes: MenuRouter[]) {
    for (const node of nodes) {
      if (node.children?.length) {
        result.push(node.id != null ? `submenu-${node.id}` : `submenu-${node.meta?.title || 'group'}`)
        walk(node.children)
      }
    }
  }

  walk(menus)
  return result
}

/** 回退侧栏默认展开的全部 submenu index */
export const FALLBACK_DEFAULT_OPENEDS = collectDefaultOpeneds([
  { id: 1, path: '', children: [{ id: 2 }] },
  { id: 20, path: '', children: [{ id: 21 }] },
  buildPersonalSidebarGroup(),
  buildAiPlatformSidebarGroup(),
  buildAdminSidebarGroup({ isAdmin: true, permissions: [] })!
])

/** 侧栏兜底：个人偏好 + 系统管理（根级，无设置中心壳层） */
export function buildSettingsSidebarFallback(auth: SidebarAuthContext): MenuRouter[] {
  const items: MenuRouter[] = [
    buildPersonalSidebarGroup(),
    buildAiPlatformSidebarGroup()
  ]
  const adminGroup = buildAdminSidebarGroup(auth)
  if (adminGroup) {
    items.push(adminGroup)
  }
  return items
}

/** @deprecated 兼容旧引用 */
export const SETTINGS_HUB_SIDEBAR_ENTRY: MenuRouter = buildSettingsSidebarTree({
  isAdmin: true,
  permissions: []
})

/**
 * 侧栏菜单收尾：缺失分组时补兜底（不再注入「设置中心」壳层）
 *
 * @param routes 后端 getRouters 原始树
 * @param auth 侧栏鉴权上下文
 */
export function finalizeSidebarMenus(routes: MenuRouter[], auth?: SidebarAuthContext): MenuRouter[] {
  const ctx = auth || { isAdmin: true, permissions: [] }
  let menus = buildSidebarMenus(routes)

  if (!hasSidebarMenuId(menus, SidebarMenuId.PERSONAL_GROUP)) {
    menus = [...menus, buildPersonalSidebarGroup()]
  }
  if (!hasSidebarMenuId(menus, SidebarMenuId.AI_PLATFORM_GROUP)) {
    menus = [...menus, buildAiPlatformSidebarGroup()]
  }
  const adminGroup = buildAdminSidebarGroup(ctx)
  if (adminGroup) {
    if (!hasSidebarMenuId(menus, SidebarMenuId.ADMIN_GROUP)) {
      menus = [...menus, adminGroup]
    } else {
      menus = mergeAdminSidebarChildren(menus, adminGroup)
    }
  }

  return menus
}

/** 用 settingsHubNav 权威子项覆盖后端系统管理分组（避免 DB visible=false 隐藏 Hub 入口） */
function mergeAdminSidebarChildren(menus: MenuRouter[], adminGroup: MenuRouter): MenuRouter[] {
  return menus.map((menu) => {
    if (menu.id === SidebarMenuId.ADMIN_GROUP) {
      return {
        ...menu,
        alwaysShow: true,
        children: adminGroup.children
      }
    }
    if (menu.children?.length) {
      return { ...menu, children: mergeAdminSidebarChildren(menu.children, adminGroup) }
    }
    return menu
  })
}

/** 树中是否已有指定菜单 ID */
function hasSidebarMenuId(menus: MenuRouter[], menuId: number): boolean {
  for (const menu of menus) {
    if (menu.id === menuId) {
      return true
    }
    if (menu.children?.length && hasSidebarMenuId(menu.children, menuId)) {
      return true
    }
  }
  return false
}

function normalizeMenuSegment(path: string | undefined): string {
  return (path || '').trim().replace(/^\//, '')
}

/** 侧栏隐藏 system 树；settings 须保留展示 */
export function shouldSkipSidebarMenu(path: string | undefined): boolean {
  if (!path) {
    return false
  }
  const normalized = normalizeMenuSegment(path)
  return STATIC_ROUTE_PREFIXES.some(
    (prefix) => normalized === prefix || normalized.startsWith(`${prefix}/`)
  )
}

/** 与静态路由重复的路径，动态注册时跳过 */
export const STATIC_ROUTE_PATHS = new Set(['/settings', 'settings'])

/** 动态菜单中跳过注册的前缀（已由静态 settingsRoutes 承载） */
export const STATIC_ROUTE_PREFIXES = ['system']

/** 已由静态 /settings 路由承载的相对 path（避免动态重复注册） */
const STATIC_SETTINGS_RELATIVE_PATHS = new Set([
  'appearance',
  'parser',
  'ai-platform',
  'mcp-doc',
  'confidence-doc',
  'admin/user',
  'admin/permission',
  'admin/dict',
  'admin/config',
  'admin/table-ui'
])

/**
 * 判断是否跳过动态路由注册
 *
 * @param path 菜单 path
 */
export function shouldSkipDynamicRoute(path: string | undefined): boolean {
  if (!path) {
    return false
  }
  const normalized = path.replace(/^\//, '')
  if (STATIC_ROUTE_PATHS.has(path) || STATIC_ROUTE_PATHS.has(normalized)) {
    return true
  }
  if (STATIC_SETTINGS_RELATIVE_PATHS.has(normalized)) {
    return true
  }
  return STATIC_ROUTE_PREFIXES.some(
    (prefix) => normalized === prefix || normalized.startsWith(`${prefix}/`)
  )
}
