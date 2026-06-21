import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { SETTINGS_ADMIN_ROUTES, LEGACY_SYSTEM_REDIRECTS } from './settingsRoutes'

/** 主布局内静态路由（详情页、设置子页等，不依赖后端菜单） */
const layoutChildren = [
  {
    path: '',
    redirect: '/dashboard',
    meta: { hidden: true }
  },
  {
    path: '/settings',
    name: 'Settings',
    component: () => import('../views/settings/index.vue'),
    redirect: '/settings/appearance',
    meta: { title: '设置中心' },
    children: [
      {
        path: 'appearance',
        name: 'SettingsAppearance',
        component: () => import('../views/settings/SettingsAppearance.vue'),
        meta: { title: '外观设置', hubGroup: 'personal' }
      },
      {
        path: 'parser',
        name: 'SettingsParser',
        component: () => import('../views/settings/SettingsParser.vue'),
        meta: { title: '解析引擎', hubGroup: 'personal' }
      },
      {
        path: 'ai',
        name: 'SettingsAi',
        component: () => import('../views/settings/SettingsAi.vue'),
        meta: { title: 'AI 分析配置', hubGroup: 'personal' }
      },
      {
        path: 'mcp',
        name: 'SettingsMcp',
        component: () => import('../views/settings/SettingsMcp.vue'),
        meta: { title: 'MCP 配置', hubGroup: 'personal' }
      },
      ...SETTINGS_ADMIN_ROUTES,
      {
        path: 'mcp-doc',
        name: 'McpDoc',
        component: () => import('../views/McpDocView.vue'),
        meta: {
          title: '接入文档',
          parent: { title: 'MCP 配置', path: '/settings/mcp' }
        }
      },
      {
        path: 'confidence-doc',
        name: 'ConfidenceDoc',
        component: () => import('../views/ConfidenceDocView.vue'),
        meta: {
          title: '打分说明',
          parent: { title: '外观设置', path: '/settings/appearance' }
        }
      }
    ]
  },
  ...LEGACY_SYSTEM_REDIRECTS,
  {
    path: '/lineage/:id/audit',
    name: 'LineageAuditDetail',
    component: () => import('../views/LineageAuditDetail.vue'),
    meta: {
      title: '冲突审核',
      hidden: true,
      parent: { title: '血缘分析', path: '/lineage' }
    }
  },
  {
    path: '/lineage/:id',
    name: 'LineageDetail',
    component: () => import('../views/LineageDetail.vue'),
    meta: {
      title: '分析详情',
      hidden: true,
      parent: { title: '血缘分析', path: '/lineage' }
    }
  },
  {
    path: '/review',
    redirect: { path: '/lineage' }
  },
  {
    path: '/ops',
    redirect: (to) => {
      const tab = to.query?.tab
      if (tab === 'monitoring' || tab === 'health' || tab === 'thread-pool') {
        return { path: '/ops/monitoring' }
      }
      return { path: '/ops/error-logs' }
    },
    meta: { hidden: true }
  }
]

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    name: 'MainLayout',
    component: () => import('../layout/MainLayout.vue'),
    children: layoutChildren
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

/** 路由守卫：token 校验与动态路由加载 */
router.beforeEach(async (to, _from, next) => {
  const auth = useAuthStore()
  const hasToken = !!auth.token

  if (hasToken) {
    if (to.path === '/login') {
      if (auth.routesGenerated) {
        next({ path: '/' })
        return
      }
      next()
      return
    }
    if (!auth.routesGenerated) {
      try {
        await auth.fetchInfo()
        await auth.generateRoutes(router)
        next({ ...to, replace: true })
      } catch {
        auth.logout()
        next({ path: '/login', query: { redirect: to.fullPath } })
      }
      return
    }
    next()
    return
  }

  if (to.meta?.public || to.path === '/login') {
    next()
    return
  }

  next({ path: '/login', query: { redirect: to.fullPath } })
})

export default router
