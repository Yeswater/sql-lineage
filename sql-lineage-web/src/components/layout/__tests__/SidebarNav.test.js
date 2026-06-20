import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import SidebarNav from '../SidebarNav.vue'

function createTestRouter() {
  const routes = [
    { path: '/', name: 'Dashboard', component: { template: '<div>工作台</div>' } },
    { path: '/lineage', name: 'LineageList', component: { template: '<div>血缘分析</div>' } },
    { path: '/data-browser', name: 'DataBrowser', component: { template: '<div>血缘浏览</div>' } },
    { path: '/flow-tracking', name: 'FlowTracking', component: { template: '<div>流程跟踪</div>' } },
    { path: '/realtime', name: 'RealtimeLineage', component: { template: '<div>实时血缘</div>' } },
    { path: '/review', name: 'AutoFixReview', component: { template: '<div>血缘审核</div>' } },
    { path: '/ops', name: 'OpsCenter', component: { template: '<div>运维中心</div>' } },
    { path: '/settings', name: 'Settings', component: { template: '<div>设置</div>' } }
  ]
  return createRouter({ history: createWebHistory(), routes })
}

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
    await wrapper.vm.$nextTick()

    const menuItems = wrapper.findAllComponents({ name: 'ElMenuItem' })
    expect(menuItems.length).toBe(8)

    const groupTitles = wrapper.findAll('.menu-group-title')
    expect(groupTitles.length).toBe(3)

    const dividers = wrapper.findAllComponents({ name: 'ElDivider' })
    expect(dividers.length).toBe(2)

    const versionText = wrapper.find('.version-text')
    expect(versionText.exists()).toBe(true)
    expect(versionText.text()).toBe('v3.5.0')
  })

  it('TC-SBNAV-02: 折叠状态只显示图标，文字隐藏', async () => {
    const wrapper = mountSidebarNav(true)
    await wrapper.vm.$nextTick()

    const menu = wrapper.find('.sidebar-menu')
    expect(menu.classes()).toContain('el-menu--collapse')

    const container = wrapper.find('.sidebar-container')
    expect(container.classes()).toContain('collapsed')

    const groupTitles = wrapper.findAll('.menu-group-title')
    expect(groupTitles.length).toBe(0)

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

    const elMenu = wrapper.findComponent({ name: 'ElMenu' })
    expect(elMenu.exists()).toBe(true)
    expect(elMenu.props('router')).toBe(true)

    const menuItems = wrapper.findAllComponents({ name: 'ElMenuItem' })
    expect(menuItems.length).toBe(8)

    expect(menuItems[0].props('index')).toBe('/')
    expect(menuItems[1].props('index')).toBe('/lineage')
    expect(menuItems[2].props('index')).toBe('/data-browser')
    expect(menuItems[3].props('index')).toBe('/flow-tracking')
    expect(menuItems[4].props('index')).toBe('/realtime')
    expect(menuItems[5].props('index')).toBe('/review')
    expect(menuItems[6].props('index')).toBe('/ops')
    expect(menuItems[7].props('index')).toBe('/settings')
  })
})
