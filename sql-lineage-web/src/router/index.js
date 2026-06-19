import { createRouter, createWebHistory } from 'vue-router'
import LineageList from '../views/LineageList.vue'
import LineageDetail from '../views/LineageDetail.vue'
import Dashboard from '../views/Dashboard.vue'
import ErrorLogView from '../views/ErrorLogView.vue'
import ThreadPoolMonitor from '../views/ThreadPoolMonitor.vue'
import FlowTrackView from '../views/FlowTrackView.vue'
import DatasourceManager from '../views/DatasourceManager.vue'
import Settings from '../views/Settings.vue'

const routes = [
  { path: '/', name: 'Dashboard', component: Dashboard, meta: { title: '工作台' } },
  { path: '/analyses', name: 'LineageList', component: LineageList, meta: { title: '分析列表' } },
  { path: '/analyses/:id', name: 'LineageDetail', component: LineageDetail, meta: { title: '血缘详情' } },
  { path: '/datasources', name: 'DatasourceManager', component: DatasourceManager, meta: { title: '数据源管理' } },
  { path: '/impact', name: 'ImpactAnalysis', component: () => import('../views/ImpactAnalysis.vue'), meta: { title: '影响分析' } },
  { path: '/trace', name: 'TraceAnalysis', component: () => import('../views/TraceAnalysis.vue'), meta: { title: '溯源分析' } },
  { path: '/import', name: 'SqlFileImport', component: () => import('../views/SqlFileImport.vue'), meta: { title: '批量导入' } },
  { path: '/settings', name: 'Settings', component: Settings, meta: { title: '系统设置' } },
  { path: '/errors', name: 'ErrorLog', component: ErrorLogView, meta: { title: '错误任务' } },
  { path: '/thread-pools', name: 'ThreadPoolMonitor', component: ThreadPoolMonitor, meta: { title: '线程池状态' } },
  { path: '/flow-tracking', name: 'FlowTrack', component: FlowTrackView, meta: { title: '流程跟踪' } },
  { path: '/realtime-lineage', name: 'RealtimeLineage', component: () => import('../views/RealtimeLineage.vue'), meta: { title: '实时血缘' } },
  { path: '/review', name: 'AutoFixReview', component: () => import('../views/AutoFixReview.vue'), meta: { title: '血缘审核' } },
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
