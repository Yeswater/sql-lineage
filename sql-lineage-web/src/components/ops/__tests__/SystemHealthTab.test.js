import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'

describe('SystemHealthTab', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('渲染三个健康卡片区域', async () => {
    const SystemHealthTab = await import('../SystemHealthTab.vue')
    const wrapper = mount(SystemHealthTab.default, {
      global: { plugins: [createPinia(), ElementPlus] }
    })
    await new Promise(r => setTimeout(r, 100))
    const cards = wrapper.findAllComponents({ name: 'ElCard' })
    expect(cards.length).toBe(3)
  })
})
