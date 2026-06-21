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
    .map((r) => ({
      ...r,
      children: r.children?.length ? buildSidebarMenus(r.children) : undefined
    }))
}

/** 与静态路由重复的路径，动态注册时跳过 */
export const STATIC_ROUTE_PATHS = new Set(['/settings', 'settings'])
