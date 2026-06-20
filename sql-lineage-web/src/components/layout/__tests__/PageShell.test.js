import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import ElementPlus from 'element-plus'
import PageShell from '../PageShell.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', meta: { title: '测试页' }, component: { template: '<div/>' } }
  ]
})

describe('PageShell', () => {
  it('table 布局应渲染 header、默认插槽与 footer', async () => {
    await router.push('/')
    await router.isReady()

    const wrapper = mount(PageShell, {
      props: { layout: 'table' },
      slots: {
        header: '<div class="test-header">筛选</div>',
        default: '<div class="test-table">表格</div>',
        footer: '<div class="test-footer">分页</div>'
      },
      global: { plugins: [router, ElementPlus] }
    })

    expect(wrapper.find('.test-header').exists()).toBe(true)
    expect(wrapper.find('.test-table').exists()).toBe(true)
    expect(wrapper.find('.test-footer').exists()).toBe(true)
    expect(wrapper.find('.page-shell__table-area').exists()).toBe(true)
  })

  it('default 布局 body 应可滚动', async () => {
    await router.push('/')
    await router.isReady()

    const wrapper = mount(PageShell, {
      props: { layout: 'default' },
      slots: { default: '<div>内容</div>' },
      global: { plugins: [router, ElementPlus] }
    })

    expect(wrapper.find('.page-shell__body--scroll').exists()).toBe(true)
  })
})
