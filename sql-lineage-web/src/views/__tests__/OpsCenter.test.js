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

vi.mock('../../api/system', () => ({
  listErrorLogs: vi.fn().mockResolvedValue({ records: [], total: 0 })
}))

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/ops', component: { template: '<div />' } },
    { path: '/ops/error-logs', component: { template: '<div />' } },
    { path: '/ops/monitoring', component: { template: '<div />' } }
  ]
})

describe('运维中心页面', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('错误日志页应渲染 ErrorLogTab', async () => {
    const page = await import('../../views/ops/error-logs/index.vue')
    const wrapper = mount(page.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    expect(wrapper.find('.ops-tab-page').exists()).toBe(true)
    expect(wrapper.text()).toContain('错误日志管理')
  })

  it('监控大盘页应渲染 MonitoringLinksTab', async () => {
    const page = await import('../../views/ops/monitoring/index.vue')
    const wrapper = mount(page.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    expect(wrapper.find('.monitoring-links').exists()).toBe(true)
  })

  it('旧 OpsCenter 应重定向到错误日志', async () => {
    await router.push('/ops')
    const OpsCenter = await import('../../views/OpsCenter.vue')
    const replaceSpy = vi.spyOn(router, 'replace')
    mount(OpsCenter.default, {
      global: { plugins: [createPinia(), ElementPlus, router] }
    })
    await router.isReady()
    expect(replaceSpy).toHaveBeenCalledWith({ path: '/ops/error-logs' })
  })
})
