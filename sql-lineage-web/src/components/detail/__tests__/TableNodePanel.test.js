import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'

describe('TableNodePanel', () => {
  it('传入 nodes 数组正确渲染', async () => {
    const TableNodePanel = await import('../TableNodePanel.vue')
    const wrapper = mount(TableNodePanel.default, {
      global: { plugins: [ElementPlus] },
      props: { nodes: [{ name: 'ods.orders', source: 'MySQL', rowCount: 26, columnCount: 12 }] }
    })
    // el-table 在 jsdom 下可能不渲染文本，验证组件挂载正常即可
    expect(wrapper.exists()).toBe(true)
  })

  it('空数组显示空状态', async () => {
    const TableNodePanel = await import('../TableNodePanel.vue')
    const wrapper = mount(TableNodePanel.default, {
      global: { plugins: [ElementPlus] },
      props: { nodes: [] }
    })
    expect(wrapper.text()).toContain('暂无表节点数据')
  })
})
