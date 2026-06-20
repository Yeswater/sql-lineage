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
    path: '/lineage/:id/audit',
    name: 'LineageAuditDetail',
    component: () => import('../views/LineageAuditDetail.vue'),
    meta: {
      title: '冲突审核',
      parent: { title: '血缘分析', path: '/lineage' }
    }
  },
  {
    path: '/lineage/:id',
    name: 'LineageDetail',
    component: () => import('../views/LineageDetail.vue'),
    meta: {
      title: '分析详情',
      parent: { title: '血缘分析', path: '/lineage' }
    }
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
    redirect: { path: '/lineage' }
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
    path: '/settings',
    component: () => import('../views/settings/SettingsLayout.vue'),
    redirect: '/settings/appearance',
    meta: { title: '系统设置' },
    children: [
      {
        path: 'appearance',
        name: 'SettingsAppearance',
        component: () => import('../views/settings/SettingsAppearance.vue'),
        meta: { title: '外观设置' }
      },
      {
        path: 'parser',
        name: 'SettingsParser',
        component: () => import('../views/settings/SettingsParser.vue'),
        meta: { title: '解析引擎' }
      },
      {
        path: 'ai',
        name: 'SettingsAi',
        component: () => import('../views/settings/SettingsAi.vue'),
        meta: { title: 'AI 模型' }
      },
      {
        path: 'mcp',
        name: 'SettingsMcp',
        component: () => import('../views/settings/SettingsMcp.vue'),
        meta: { title: 'MCP 配置' }
      },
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
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
