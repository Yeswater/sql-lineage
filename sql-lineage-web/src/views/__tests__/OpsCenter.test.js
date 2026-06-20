import { describe, it, expect, beforeEach } from 'vitest'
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

  it('用例3: el-tabs 渲染三个 Tab', async () => {
    const OpsCenter = await import('../../views/OpsCenter.vue')
    const wrapper = mount(OpsCenter.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    const tabs = wrapper.findAllComponents({ name: 'ElTabPane' })
    expect(tabs.length).toBe(3)
  })

  it('默认显示错误日志 Tab', async () => {
    const OpsCenter = await import('../../views/OpsCenter.vue')
    const wrapper = mount(OpsCenter.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    const elTabs = wrapper.findComponent({ name: 'ElTabs' })
    expect(elTabs.exists()).toBe(true)
    expect(elTabs.props('modelValue')).toBe('error-logs')
  })
})
