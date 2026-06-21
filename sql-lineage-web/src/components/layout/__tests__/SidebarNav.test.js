import { describe, it, expect, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createRouter, createWebHistory } from 'vue-router'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import SidebarNav from '../SidebarNav.vue'
import { FALLBACK_DEFAULT_OPENEDS } from '../../../utils/permission'

function createTestRouter() {
  const routes = [
    { path: '/dashboard', name: 'Dashboard', component: { template: '<div>AI 工作区</div>' } },
    { path: '/lineage', name: 'LineageList', component: { template: '<div>血缘分析</div>' } },
    { path: '/settings/appearance', name: 'SettingsAppearance', component: { template: '<div>外观</div>' } }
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

  it('TC-SBNAV-01: 展开状态应渲染回退导航与子菜单', async () => {
    const wrapper = mountSidebarNav(false)
    await wrapper.vm.$nextTick()

    const subMenus = wrapper.findAllComponents({ name: 'ElSubMenu' })
    expect(subMenus.length).toBeGreaterThanOrEqual(3)

    const menuItems = wrapper.findAllComponents({ name: 'ElMenuItem' })
    expect(menuItems.length).toBeGreaterThanOrEqual(10)

    const elMenu = wrapper.findComponent({ name: 'ElMenu' })
    expect(elMenu.props('defaultOpeneds')).toEqual(FALLBACK_DEFAULT_OPENEDS)

    const versionText = wrapper.find('.version-text')
    expect(versionText.exists()).toBe(true)
    expect(versionText.text()).toBe('v3.5.0')
  })

  it('TC-SBNAV-02: 折叠状态只显示图标，文字隐藏', async () => {
    const wrapper = mountSidebarNav(true)
    await wrapper.vm.$nextTick()

    const menu = wrapper.find('.sidebar-menu')
    expect(menu.classes()).toContain('el-menu--collapse')
  })

  it('TC-SBNAV-03: el-menu 启用了 router 模式', async () => {
    const wrapper = mountSidebarNav(false)
    await wrapper.vm.$nextTick()

    const elMenu = wrapper.findComponent({ name: 'ElMenu' })
    expect(elMenu.exists()).toBe(true)
    expect(elMenu.props('router')).toBe(true)
  })
})
