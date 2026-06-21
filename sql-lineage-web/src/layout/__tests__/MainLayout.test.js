import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import MainLayout from '../../layout/MainLayout.vue'

vi.mock('../../components/AIChatWidget.vue', () => ({
  default: {
    name: 'AIChatWidget',
    props: ['analysisId'],
    template: '<div class="mock-ai-chat-widget" />'
  }
}))

vi.mock('../../stores/analysisStore', () => ({
  useAnalysisStore: () => ({
    loadSystemConfig: vi.fn()
  })
}))

function createTestRouter(initialPath) {
  const routes = [
    {
      path: '/',
      component: MainLayout,
      children: [
        { path: 'dashboard', name: 'Dashboard', component: { template: '<div>工作区</div>' } },
        { path: 'lineage', name: 'LineageList', component: { template: '<div>血缘</div>' } }
      ]
    }
  ]
  const router = createRouter({ history: createWebHistory(), routes })
  return router.push(initialPath).then(() => router)
}

describe('MainLayout AI 工作区', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('TC-ML-01: /dashboard 不渲染 AIChatWidget', async () => {
    const router = await createTestRouter('/dashboard')
    const wrapper = mount(MainLayout, {
      global: { plugins: [router, ElementPlus] }
    })
    await flushPromises()

    expect(wrapper.find('.mock-ai-chat-widget').exists()).toBe(false)
  })

  it('TC-ML-02: 其他业务页仍渲染 AIChatWidget', async () => {
    const router = await createTestRouter('/lineage')
    const wrapper = mount(MainLayout, {
      global: { plugins: [router, ElementPlus] }
    })
    await flushPromises()

    expect(wrapper.find('.mock-ai-chat-widget').exists()).toBe(true)
  })
})
