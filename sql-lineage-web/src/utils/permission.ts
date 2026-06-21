import type { RouteRecordRaw } from 'vue-router'
import type { MenuRouter } from '../api/auth'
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

/** 侧边栏展示用菜单（保留 hidden 以外的原始结构） */
export function buildSidebarMenus(routes: MenuRouter[]): MenuRouter[] {
  return routes
    .filter((r) => !r.hidden)
    .filter((r) => !shouldSkipSidebarMenu(r.path))
    .map((r) => ({
      ...r,
      children: r.children?.length ? buildSidebarMenus(r.children) : undefined
    }))
    .filter((r) => !(r.children && r.children.length === 0 && !r.component))
}

/** 设置中心侧栏兜底项（登录用户始终可见，路由由静态 /settings 承载） */
export const SETTINGS_HUB_SIDEBAR_ENTRY: MenuRouter = {
  id: 22,
  path: 'settings',
  name: 'Settings',
  meta: { title: '设置中心', icon: 'Setting' }
}

/**
 * 侧栏菜单收尾：补全设置中心、统一标题
 *
 * @param routes 后端 getRouters 原始树
 */
export function finalizeSidebarMenus(routes: MenuRouter[]): MenuRouter[] {
  let menus = buildSidebarMenus(routes)
  menus = normalizeSettingsHubTitles(menus)
  if (!containsSettingsHub(menus)) {
    menus = [...menus, { ...SETTINGS_HUB_SIDEBAR_ENTRY }]
  }
  return menus
}

/** 树中是否已有 settings 入口 */
function containsSettingsHub(menus: MenuRouter[]): boolean {
  for (const menu of menus) {
    if (normalizeMenuSegment(menu.path) === 'settings') {
      return true
    }
    if (menu.children?.length && containsSettingsHub(menu.children)) {
      return true
    }
  }
  return false
}

/** 将 settings 菜单标题统一为「设置中心」 */
function normalizeSettingsHubTitles(menus: MenuRouter[]): MenuRouter[] {
  return menus.map((menu) => {
    const next = { ...menu }
    if (normalizeMenuSegment(menu.path) === 'settings' && next.meta) {
      next.meta = { ...next.meta, title: '设置中心' }
    }
    if (menu.children?.length) {
      next.children = normalizeSettingsHubTitles(menu.children)
    }
    return next
  })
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
  return STATIC_ROUTE_PREFIXES.some(
    (prefix) => normalized === prefix || normalized.startsWith(`${prefix}/`)
  )
}
