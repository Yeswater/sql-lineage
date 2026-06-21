import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import TopBar from '../TopBar.vue'

// Mock useTheme composable
vi.mock('../../../composables/useTheme', () => ({
  useTheme: () => ({
    isDark: { value: false },
    toggleTheme: vi.fn(),
    setTheme: vi.fn()
  })
}))

/**
 * 挂载 TopBar 的辅助函数
 */
function mountTopBar() {
  const pinia = createPinia()
  return mount(TopBar, {
    global: {
      plugins: [pinia, ElementPlus]
    }
  })
}

describe('TopBar 组件', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('TC-TOPBAR-01: 渲染折叠按钮、Logo、平台名称、搜索占位、通知占位', () => {
    const wrapper = mountTopBar()

    // 验证折叠按钮存在
    const collapseBtn = wrapper.find('.collapse-btn')
    expect(collapseBtn.exists()).toBe(true)

    // 验证 Logo 图标存在（DataAnalysis icon）
    const logoIcon = wrapper.find('.logo-icon')
    expect(logoIcon.exists()).toBe(true)

    // 验证平台名称
    const platformName = wrapper.find('.platform-name')
    expect(platformName.exists()).toBe(true)
    expect(platformName.text()).toBe('SQL 血缘分析平台')

    // 验证搜索占位区域
    const searchPlaceholder = wrapper.find('.search-placeholder')
    expect(searchPlaceholder.exists()).toBe(true)
    expect(searchPlaceholder.text()).toContain('搜索表名')
    expect(searchPlaceholder.text()).toContain('Ctrl+K')

    // 验证主题切换按钮存在
    const themeBtn = wrapper.find('.theme-btn')
    expect(themeBtn.exists()).toBe(true)

    // 验证用户菜单
    expect(wrapper.find('.user-trigger').exists()).toBe(true)
  })

  it('TC-TOPBAR-02: 点击折叠按钮应触发 toggle-sidebar emit', async () => {
    const wrapper = mountTopBar()

    // 点击折叠按钮
    const collapseBtn = wrapper.find('.collapse-btn')
    await collapseBtn.trigger('click')

    // 验证 emit
    expect(wrapper.emitted('toggle-sidebar')).toBeTruthy()
    expect(wrapper.emitted('toggle-sidebar').length).toBe(1)
  })
})
