import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import ElementPlus from 'element-plus'
import AppBreadcrumb from '../AppBreadcrumb.vue'

describe('AppBreadcrumb', () => {
  it('应渲染 matched 路由标题链', async () => {
    const router = createRouter({
      history: createWebHistory(),
      routes: [
        { path: '/lineage', meta: { title: '血缘分析' }, component: { template: '<div/>' } }
      ]
    })

    await router.push('/lineage')
    await router.isReady()

    const wrapper = mount(AppBreadcrumb, {
      global: { plugins: [router, ElementPlus] }
    })

    expect(wrapper.text()).toContain('血缘分析')
  })

  it('应插入 meta.parent 作为中间级面包屑', async () => {
    const router = createRouter({
      history: createWebHistory(),
      routes: [
        {
          path: '/lineage/:id',
          meta: {
            title: '分析详情',
            parent: { title: '血缘分析', path: '/lineage' }
          },
          component: { template: '<div/>' }
        }
      ]
    })

    await router.push('/lineage/1')
    await router.isReady()

    const wrapper = mount(AppBreadcrumb, {
      global: { plugins: [router, ElementPlus] }
    })

    expect(wrapper.text()).toContain('血缘分析')
    expect(wrapper.text()).toContain('分析详情')
  })
})
