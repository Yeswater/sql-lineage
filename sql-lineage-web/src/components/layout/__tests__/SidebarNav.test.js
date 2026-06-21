import { describe, it, expect, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import SidebarNav from '../SidebarNav.vue'

function createTestRouter() {
  const routes = [
    { path: '/dashboard', name: 'Dashboard', component: { template: '<div>AI 工作区</div>' } },
    { path: '/lineage', name: 'LineageList', component: { template: '<div>血缘分析</div>' } },
    { path: '/data-browser', name: 'DataBrowser', component: { template: '<div>血缘图谱</div>' } },
    { path: '/flow-tracking', name: 'FlowTracking', component: { template: '<div>流程跟踪</div>' } },
    { path: '/realtime', name: 'RealtimeLineage', component: { template: '<div>实时血缘</div>' } },
    { path: '/ops', name: 'OpsCenter', component: { template: '<div>运维中心</div>' } },
    { path: '/settings', name: 'Settings', component: { template: '<div>平台配置</div>' } }
  ]
  return createRouter({ history: createWebHistory(), routes })
}

function mountSidebarNav(collapsed = false) {
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createTestRouter()

  return mount(SidebarNav, {
    global: {
      plugins: [pinia, router, ElementPlus]
    },
    props: { collapsed }
  })
}

describe('SidebarNav 组件', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('TC-SBNAV-01: 展开状态应渲染回退导航项', async () => {
    const wrapper = mountSidebarNav(false)
    await wrapper.vm.$nextTick()

    const menuItems = wrapper.findAllComponents({ name: 'ElMenuItem' })
    expect(menuItems.length).toBe(7)

    const groupTitles = wrapper.findAll('.menu-group-title')
    expect(groupTitles.length).toBe(3)
    expect(groupTitles[0].text()).toBe('血缘工作台')
    expect(groupTitles[1].text()).toBe('运维观测')
    expect(groupTitles[2].text()).toBe('设置中心')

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
  })

  it('TC-SBNAV-03: el-menu 启用了 router 模式', async () => {
    const wrapper = mountSidebarNav(false)
    await wrapper.vm.$nextTick()

    const elMenu = wrapper.findComponent({ name: 'ElMenu' })
    expect(elMenu.exists()).toBe(true)
    expect(elMenu.props('router')).toBe(true)

    const menuItems = wrapper.findAllComponents({ name: 'ElMenuItem' })
    expect(menuItems.length).toBe(7)
    expect(menuItems[0].props('index')).toBe('/dashboard')
    expect(menuItems[6].props('index')).toBe('/settings')
  })
})
