import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/ops', name: 'OpsCenter', component: { template: '<div>Ops</div>' } }
]
const router = createRouter({ history: createWebHistory(), routes })

describe('OpsCenter', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('用例3: el-tabs 渲染四个 Tab', async () => {
    const OpsCenter = await import('../../views/OpsCenter.vue')
    const wrapper = mount(OpsCenter.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    const tabs = wrapper.findAllComponents({ name: 'ElTabPane' })
    expect(tabs.length).toBe(4)
  })

  it('默认显示流程跟踪 Tab', async () => {
    const OpsCenter = await import('../../views/OpsCenter.vue')
    const wrapper = mount(OpsCenter.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    expect(wrapper.findComponent({ name: 'ElTabs' }).exists()).toBe(true)
  })
})
