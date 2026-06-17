import { createRouter, createWebHistory } from 'vue-router'
import LineageList from '../views/LineageList.vue'
import LineageDetail from '../views/LineageDetail.vue'

const routes = [
  {
    path: '/',
    name: 'LineageList',
    component: LineageList,
    meta: { title: '分析列表' }
  },
  {
    path: '/detail/:id',
    name: 'LineageDetail',
    component: LineageDetail,
    meta: { title: '血缘详情' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
