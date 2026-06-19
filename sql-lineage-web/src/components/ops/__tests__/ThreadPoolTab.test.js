import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'

describe('ThreadPoolTab', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('显示系统管理提示信息', async () => {
    const ThreadPoolTab = await import('../ThreadPoolTab.vue')
    const wrapper = mount(ThreadPoolTab.default, {
      global: { plugins: [createPinia(), ElementPlus] }
    })
    // 等待异步加载
    await new Promise(r => setTimeout(r, 100))
    const alert = wrapper.findComponent({ name: 'ElAlert' })
    expect(alert.exists()).toBe(true)
  })
})
