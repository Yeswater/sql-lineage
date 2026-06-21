import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { Router, RouteRecordRaw } from 'vue-router'
import {
  login as loginApi,
  getInfo,
  getRouters,
  type UserInfo,
  type MenuRouter
} from '../api/auth'
import {
  filterAsyncRouter,
  finalizeSidebarMenus,
  computeSidebarMenuKey,
  STATIC_ROUTE_PATHS,
  shouldSkipDynamicRoute
} from '../utils/permission'

const TOKEN_KEY = 'token'

/** 过滤与静态路由重复项 */
function dedupeRoutes(routes: RouteRecordRaw[]): RouteRecordRaw[] {
  return routes.filter((r) => {
    const path = typeof r.path === 'string' ? r.path : ''
    if (shouldSkipDynamicRoute(path)) {
      return false
    }
    if (r.path && STATIC_ROUTE_PATHS.has(r.path)) {
      return false
    }
    if (r.children?.length) {
      r.children = dedupeRoutes(r.children)
    }
    return true
  })
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const userInfo = ref<UserInfo | null>(null)
  const permissions = ref<string[]>([])
  const dynamicMenus = ref<MenuRouter[]>([])
  const sidebarMenuKey = ref('')
  const dynamicRoutes = ref<RouteRecordRaw[]>([])
  const routesGenerated = ref(false)

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => userInfo.value?.roles?.includes('admin') ?? false)

  /** 持久化 token */
  function setToken(value: string) {
    token.value = value
    if (value) {
      localStorage.setItem(TOKEN_KEY, value)
    } else {
      localStorage.removeItem(TOKEN_KEY)
    }
  }

  /** 登录并保存 token */
  async function login(username: string, password: string) {
    const res = await loginApi({ username, password })
    setToken(res.token)
  }

  /** 清除登录态 */
  function logout() {
    setToken('')
    userInfo.value = null
    permissions.value = []
    dynamicMenus.value = []
    sidebarMenuKey.value = ''
    dynamicRoutes.value = []
    routesGenerated.value = false
  }

  /** 拉取用户信息与权限 */
  async function fetchInfo() {
    const info = await getInfo()
    userInfo.value = info
    permissions.value = [...(info.permissions || [])]
    return info
  }

  /** 拉取后端路由菜单 */
  async function fetchRouters() {
    const routers = await getRouters()
    dynamicMenus.value = finalizeSidebarMenus(routers, {
      isAdmin: isAdmin.value,
      permissions: permissions.value
    })
    sidebarMenuKey.value = computeSidebarMenuKey(dynamicMenus.value)
    return routers
  }

  /**
   * 将后端路由转为 Vue Router 记录并动态注册
   *
   * @param router Vue Router 实例
   */
  async function generateRoutes(router: Router) {
    const routers = await fetchRouters()
    let accessRoutes = filterAsyncRouter(routers)
    accessRoutes = dedupeRoutes(accessRoutes)

    accessRoutes.forEach((route) => {
      router.addRoute('MainLayout', route)
    })

    dynamicRoutes.value = accessRoutes
    routesGenerated.value = true
    return accessRoutes
  }

  /** 重置动态路由状态（登出后重建 router 时调用） */
  function resetRoutes() {
    dynamicRoutes.value = []
    dynamicMenus.value = []
    sidebarMenuKey.value = ''
    routesGenerated.value = false
  }

  return {
    token,
    userInfo,
    permissions,
    dynamicMenus,
    sidebarMenuKey,
    dynamicRoutes,
    routesGenerated,
    isLoggedIn,
    isAdmin,
    login,
    logout,
    fetchInfo,
    fetchRouters,
    generateRoutes,
    resetRoutes,
    setToken
  }
})
