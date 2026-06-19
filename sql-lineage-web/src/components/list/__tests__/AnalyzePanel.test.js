import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'

describe('AnalyzePanel', () => {
  it('空 SQL 时分析按钮禁用', async () => {
    const AnalyzePanel = await import('../AnalyzePanel.vue')
    const wrapper = mount(AnalyzePanel.default, {
      global: { plugins: [ElementPlus] }
    })
    const btn = wrapper.findComponent({ name: 'ElButton' })
    expect(btn.props('disabled')).toBe(true)
  })

  it('点击分析按钮触发 analyze 事件', async () => {
    const AnalyzePanel = await import('../AnalyzePanel.vue')
    const wrapper = mount(AnalyzePanel.default, {
      global: { plugins: [ElementPlus] }
    })
    // Set SQL text
    const textarea = wrapper.find('textarea')
    await textarea.setValue('SELECT * FROM orders')
    const btn = wrapper.findComponent({ name: 'ElButton' })
    await btn.trigger('click')
    expect(wrapper.emitted('analyze')).toBeTruthy()
  })
})
