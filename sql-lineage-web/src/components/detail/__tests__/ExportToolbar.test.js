import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'

describe('ExportToolbar', () => {
  it('渲染三个导出按钮', async () => {
    const ExportToolbar = await import('../ExportToolbar.vue')
    const wrapper = mount(ExportToolbar.default, {
      global: { plugins: [ElementPlus] }
    })
    const buttons = wrapper.findAllComponents({ name: 'ElButton' })
    expect(buttons.length).toBe(3)
  })

  it('exporting 时按钮禁用', async () => {
    const ExportToolbar = await import('../ExportToolbar.vue')
    const wrapper = mount(ExportToolbar.default, {
      global: { plugins: [ElementPlus] },
      props: { exporting: true }
    })
    const buttons = wrapper.findAllComponents({ name: 'ElButton' })
    buttons.forEach(btn => {
      expect(btn.props('disabled')).toBe(true)
    })
  })
})
