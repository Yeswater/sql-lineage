import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  // ====== 新路由 ======
  {
    path: '/',
    name: 'Dashboard',
    component: () => import('../views/Dashboard.vue'),
    meta: { title: '工作台' }
  },
  {
    path: '/lineage',
    name: 'LineageList',
    component: () => import('../views/LineageList.vue'),
    meta: { title: '血缘分析' }
  },
  {
    path: '/lineage/:id',
    name: 'LineageDetail',
    component: () => import('../views/LineageDetail.vue'),
    meta: { title: '血缘详情' }
  },
  {
    path: '/data-browser',
    name: 'DataBrowser',
    component: () => import('../views/DataBrowser.vue'),
    meta: { title: '血缘浏览' }
  },
  {
    path: '/datasources',
    name: 'DatasourceManager',
    component: () => import('../views/DatasourceManager.vue'),
    meta: { title: '数据源管理' }
  },
  {
    path: '/import',
    name: 'SqlFileImport',
    component: () => import('../views/SqlFileImport.vue'),
    meta: { title: '批量导入' }
  },
  {
    path: '/realtime',
    name: 'RealtimeLineage',
    component: () => import('../views/RealtimeLineage.vue'),
    meta: { title: '实时血缘' }
  },
  {
    path: '/review',
    name: 'AutoFixReview',
    component: () => import('../views/AutoFixReview.vue'),
    meta: { title: '血缘审核' }
  },
  // === 运维中心（合并入口）===
  {
    path: '/ops',
    name: 'OpsCenter',
    component: () => import('../views/OpsCenter.vue'),
    meta: { title: '运维中心' }
  },
  // === 旧单独运维页面（保留兼容）===
  {
    path: '/flow-tracking',
    name: 'FlowTracking',
    component: () => import('../views/FlowTracking.vue'),
    meta: { title: '流程跟踪' }
  },
  {
    path: '/settings/mcp-doc',
    name: 'McpDoc',
    component: () => import('../views/McpDocView.vue'),
    meta: { title: 'MCP 接入文档' }
  },
  {
    path: '/errors',
    name: 'ErrorLog',
    component: () => import('../views/ErrorLogView.vue'),
    meta: { title: '错误任务' }
  },
  {
    path: '/thread-pools',
    name: 'ThreadPoolMonitor',
    component: () => import('../views/ThreadPoolMonitor.vue'),
    meta: { title: '线程池状态' }
  },
  {
    path: '/settings',
    name: 'Settings',
    component: () => import('../views/Settings.vue'),
    meta: { title: '系统设置' }
  },

  // ====== 旧路径兼容重定向 ======
  {
    path: '/analyses',
    redirect: '/lineage'
  },
  {
    path: '/analyses/:id',
    redirect: to => ({ path: '/lineage/' + to.params.id })
  },
  {
    path: '/realtime-lineage',
    redirect: '/realtime'
  },
  {
    path: '/impact',
    redirect: '/data-browser'
  },
  {
    path: '/trace',
    redirect: '/data-browser'
  },
  // 旧运维路径重定向到统一 OpsCenter
  {
    path: '/flow-trace',
    redirect: '/ops?tab=flow-trace'
  },
  {
    path: '/thread-pool',
    redirect: '/ops?tab=thread-pool'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
