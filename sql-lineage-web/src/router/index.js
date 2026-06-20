import { createRouter, createWebHistory } from 'vue-router'

const routes = [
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
  {
    path: '/ops',
    name: 'OpsCenter',
    component: () => import('../views/OpsCenter.vue'),
    meta: { title: '运维中心' }
  },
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
    path: '/settings',
    name: 'Settings',
    component: () => import('../views/Settings.vue'),
    meta: { title: '系统设置' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
