import { describe, it, expect } from 'vitest'
import { finalizeSidebarMenus, SETTINGS_HUB_SIDEBAR_ENTRY } from '../permission'
import type { MenuRouter } from '../../api/auth'

describe('finalizeSidebarMenus', () => {
  it('保留后端 settings 菜单且标题统一为设置中心', () => {
    const routes: MenuRouter[] = [
      {
        path: '',
        meta: { title: '血缘工作台' },
        children: [{ path: 'dashboard', meta: { title: 'AI 工作区' } }]
      },
      {
        path: 'settings',
        meta: { title: '平台配置' }
      }
    ]

    const menus = finalizeSidebarMenus(routes)
    const settings = menus.find((m) => m.path === 'settings')
    expect(settings).toBeTruthy()
    expect(settings?.meta?.title).toBe('设置中心')
  })

  it('后端无 settings 时注入兜底项', () => {
    const routes: MenuRouter[] = [
      { path: 'dashboard', meta: { title: 'AI 工作区' } }
    ]

    const menus = finalizeSidebarMenus(routes)
    expect(menus.some((m) => m.path === SETTINGS_HUB_SIDEBAR_ENTRY.path)).toBe(true)
  })

  it('侧栏过滤 system 前缀但不过滤 settings', () => {
    const routes: MenuRouter[] = [
      { path: 'settings', meta: { title: '设置中心' } },
      { path: 'system', meta: { title: '系统管理' }, children: [{ path: 'user', meta: { title: '用户' } }] }
    ]

    const menus = finalizeSidebarMenus(routes)
    expect(menus.some((m) => m.path === 'settings')).toBe(true)
    expect(menus.some((m) => m.path === 'system')).toBe(false)
  })
})
