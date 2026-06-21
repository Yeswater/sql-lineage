import { describe, it, expect, beforeEach, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import { createRouter, createWebHistory } from 'vue-router'

vi.mock('../../api/ops', () => ({
  fetchMonitoringLinks: vi.fn().mockResolvedValue([
    {
      id: 'grafana-overview',
      title: 'Grafana 系统监控大盘',
      description: 'JVM、HTTP',
      url: 'http://localhost:3000/d/sql-lineage-overview/sql-lineage-platform?orgId=1',
      embedUrl:
        'http://localhost:3000/d/sql-lineage-overview/sql-lineage-platform?orgId=1&kiosk=tv',
      external: true
    }
  ])
}))

const routes = [
  { path: '/ops', name: 'OpsCenter', component: { template: '<div>Ops</div>' } }
]
const router = createRouter({ history: createWebHistory(), routes })

describe('OpsCenter', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('el-tabs 渲染错误日志与监控大盘两个 Tab', async () => {
    const OpsCenter = await import('../../views/OpsCenter.vue')
    const wrapper = mount(OpsCenter.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    const tabs = wrapper.findAllComponents({ name: 'ElTabPane' })
    expect(tabs.length).toBe(2)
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
