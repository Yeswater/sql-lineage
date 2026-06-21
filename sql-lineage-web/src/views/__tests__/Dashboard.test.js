import { describe, it, expect, beforeAll, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import Dashboard from '../Dashboard.vue'

vi.mock('../../api/ai', () => ({
  listActiveAiModels: vi.fn().mockResolvedValue([]),
  listChatSessions: vi.fn().mockResolvedValue([]),
  listChatMessages: vi.fn().mockResolvedValue([]),
  createChatSession: vi.fn().mockResolvedValue({ id: 1, title: '新对话' }),
  deleteChatSession: vi.fn().mockResolvedValue(undefined),
  sendChatMessage: vi.fn().mockResolvedValue({ reply: 'ok', toolCalls: [] })
}))

vi.mock('../../api/chatStream', () => ({
  streamChatMessage: vi.fn()
}))

vi.mock('../../api/system', () => ({
  getFlowNodes: vi.fn().mockResolvedValue([])
}))

beforeAll(() => {
  global.ResizeObserver = class {
    observe() {}
    unobserve() {}
    disconnect() {}
  }
})

describe('Dashboard AI 工作区', () => {
  it('TC-DASH-01: 应渲染三栏工作区骨架且无统计卡片', async () => {
    const router = createRouter({
      history: createWebHistory(),
      routes: [{ path: '/dashboard', component: Dashboard }]
    })
    await router.push('/dashboard')
    await router.isReady()

    const wrapper = mount(Dashboard, {
      global: { plugins: [router, ElementPlus, createPinia()] }
    })

    expect(wrapper.find('.ai-workspace').exists()).toBe(true)
    expect(wrapper.find('.workspace-composer').exists()).toBe(true)
    expect(wrapper.find('.stat-card').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('快速分析')
    expect(wrapper.text()).not.toContain('最近分析')
  })

  it('TC-DASH-02: 双栏骨架 + 上下文抽屉入口（US927）', async () => {
    const router = createRouter({
      history: createWebHistory(),
      routes: [{ path: '/dashboard', component: Dashboard }]
    })
    await router.push('/dashboard')
    await router.isReady()

    const wrapper = mount(Dashboard, {
      global: { plugins: [router, ElementPlus, createPinia()] }
    })

    const outer = wrapper.find('.ai-workspace-outer')
    expect(outer.exists()).toBe(true)
    expect(wrapper.find('.ai-workspace-left-split').exists()).toBe(true)
    expect(wrapper.find('.workspace-context-triggers').exists()).toBe(true)
    expect(wrapper.find('.ai-workspace-inner').exists()).toBe(false)
  })
})
