import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import SidebarNav from '../SidebarNav.vue'

/**
 * 创建测试用的路由实例
 */
function createTestRouter() {
  const routes = [
    { path: '/', name: 'Dashboard', component: { template: '<div>工作台</div>' } },
    { path: '/lineage', name: 'LineageList', component: { template: '<div>血缘分析</div>' } },
    { path: '/datasources', name: 'DatasourceManager', component: { template: '<div>数据源</div>' } },
    { path: '/import', name: 'SqlFileImport', component: { template: '<div>批量导入</div>' } },
    { path: '/realtime', name: 'RealtimeLineage', component: { template: '<div>实时血缘</div>' } },
    { path: '/review', name: 'AutoFixReview', component: { template: '<div>血缘审核</div>' } },
    { path: '/flow-tracking', name: 'FlowTrack', component: { template: '<div>运维中心</div>' } },
    { path: '/settings', name: 'Settings', component: { template: '<div>设置</div>' } }
  ]
  return createRouter({ history: createWebHistory(), routes })
}

/**
 * 挂载 SidebarNav 的辅助函数
 */
function mountSidebarNav(collapsed = false) {
  const router = createTestRouter()
  const app = createApp()
  app.use(ElementPlus)

  return mount(SidebarNav, {
    global: {
      plugins: [router, ElementPlus]
    },
    props: { collapsed }
  })
}

describe('SidebarNav 组件', () => {
  it('TC-SBNAV-01: 展开状态应渲染所有 8 个导航项', async () => {
    const wrapper = mountSidebarNav(false)

    // 等待 Vue Router 初始化
    await wrapper.vm.$nextTick()

    // 查询所有 el-menu-item
    const menuItems = wrapper.findAllComponents({ name: 'ElMenuItem' })
    expect(menuItems.length).toBe(8)

    // 验证分组标题存在
    const groupTitles = wrapper.findAll('.menu-group-title')
    expect(groupTitles.length).toBe(3)
    expect(groupTitles[0].text()).toBe('核心业务')
    expect(groupTitles[1].text()).toBe('智能分析')
    expect(groupTitles[2].text()).toBe('系统')

    // 验证分隔线存在
    const dividers = wrapper.findAllComponents({ name: 'ElDivider' })
    expect(dividers.length).toBe(2)

    // 验证底部版本号
    const versionText = wrapper.find('.version-text')
    expect(versionText.exists()).toBe(true)
    expect(versionText.text()).toBe('v3.5.0')
  })

  it('TC-SBNAV-02: 折叠状态只显示图标，文字隐藏', async () => {
    const wrapper = mountSidebarNav(true)
    await wrapper.vm.$nextTick()

    // 折叠时 el-menu 有 el-menu--collapse class
    const menu = wrapper.find('.sidebar-menu')
    expect(menu.classes()).toContain('el-menu--collapse')

    // 折叠时侧栏容器有 collapsed class
    const container = wrapper.find('.sidebar-container')
    expect(container.classes()).toContain('collapsed')

    // 折叠时不显示分组标题
    const groupTitles = wrapper.findAll('.menu-group-title')
    expect(groupTitles.length).toBe(0)

    // 折叠时版本号仍显示
    const versionText = wrapper.find('.version-text')
    expect(versionText.exists()).toBe(true)
  })

  it('TC-SBNAV-03: el-menu 启用了 router 模式', async () => {
    const wrapper = mount(SidebarNav, {
      global: {
        plugins: [createTestRouter(), ElementPlus]
      },
      props: { collapsed: false }
    })
    await wrapper.vm.$nextTick()

    // el-menu 启用了 router 属性
    const elMenu = wrapper.findComponent({ name: 'ElMenu' })
    expect(elMenu.exists()).toBe(true)
    expect(elMenu.props('router')).toBe(true)

    // 验证 8 个导航项全部渲染
    const menuItems = wrapper.findAllComponents({ name: 'ElMenuItem' })
    expect(menuItems.length).toBe(8)

    // 验证各菜单项的 index 正确
    expect(menuItems[0].props('index')).toBe('/')
    expect(menuItems[1].props('index')).toBe('/lineage')
    expect(menuItems[2].props('index')).toBe('/datasources')
    expect(menuItems[3].props('index')).toBe('/import')
    expect(menuItems[4].props('index')).toBe('/realtime')
    expect(menuItems[5].props('index')).toBe('/review')
    expect(menuItems[6].props('index')).toBe('/flow-tracking')
    expect(menuItems[7].props('index')).toBe('/settings')
  })
})
