import { describe, it, expect } from 'vitest'
import {
  finalizeSidebarMenus,
  buildSidebarMenus,
  computeSidebarMenuKey,
  buildPersonalSidebarGroup,
  buildAdminSidebarGroup,
  buildAiPlatformSidebarGroup
} from '../permission'
import { SidebarMenuId } from '../../shared/sidebarMenuIds'
import type { MenuRouter } from '../../api/auth'

describe('finalizeSidebarMenus', () => {
  it('后端有个人偏好分组时不再注入设置中心壳层', () => {
    const routes: MenuRouter[] = [
      {
        id: SidebarMenuId.PERSONAL_GROUP,
        path: '',
        menuType: 'M',
        meta: { title: '个人偏好' },
        children: [{ id: 2211, path: 'appearance', meta: { title: '外观设置' } }]
      }
    ]

    const menus = finalizeSidebarMenus(routes)
    expect(menus.some((m) => m.id === 22)).toBe(false)
    expect(menus.some((m) => m.id === SidebarMenuId.PERSONAL_GROUP)).toBe(true)
  })

  it('后端无设置分组时补根级个人偏好与系统管理', () => {
    const routes: MenuRouter[] = [
      { path: 'dashboard', meta: { title: 'AI 工作区' } }
    ]

    const menus = finalizeSidebarMenus(routes, { isAdmin: true, permissions: [] })
    expect(menus.some((m) => m.id === 22)).toBe(false)
    expect(menus.some((m) => m.id === SidebarMenuId.PERSONAL_GROUP)).toBe(true)
    expect(menus.some((m) => m.id === SidebarMenuId.AI_PLATFORM_GROUP)).toBe(true)
    expect(menus.some((m) => m.id === SidebarMenuId.ADMIN_GROUP)).toBe(true)
  })

  it('侧栏过滤 system 前缀', () => {
    const routes: MenuRouter[] = [
      { id: SidebarMenuId.PERSONAL_GROUP, path: '', meta: { title: '个人偏好' } },
      { path: 'system', meta: { title: '系统管理' }, children: [{ path: 'user', meta: { title: '用户' } }] }
    ]

    const menus = finalizeSidebarMenus(routes)
    expect(menus.some((m) => m.path === 'system')).toBe(false)
  })

  it('空目录仍保留在侧栏', () => {
    const routes: MenuRouter[] = [
      {
        path: 'ops',
        menuType: 'M',
        alwaysShow: true,
        meta: { title: '运维中心' },
        children: []
      }
    ]

    const menus = buildSidebarMenus(routes)
    expect(menus).toHaveLength(1)
    expect(menus[0].children).toEqual([])
  })

  it('computeSidebarMenuKey 随菜单 ID 集合变化', () => {
    const before: MenuRouter[] = [
      { id: 1, path: 'dashboard', meta: { title: 'AI 工作区' } },
      { id: 2, path: 'lineage', meta: { title: '血缘分析' } }
    ]
    const after: MenuRouter[] = [{ id: 1, path: 'dashboard', meta: { title: 'AI 工作区' } }]

    expect(computeSidebarMenuKey(before)).not.toBe(computeSidebarMenuKey(after))
    expect(computeSidebarMenuKey([])).toBe('sidebar-empty')
  })

  it('buildPersonalSidebarGroup 与 buildAdminSidebarGroup 为根级节点', () => {
    expect(buildPersonalSidebarGroup().id).toBe(SidebarMenuId.PERSONAL_GROUP)
    expect(buildAiPlatformSidebarGroup().id).toBe(SidebarMenuId.AI_PLATFORM_GROUP)
    expect(buildAdminSidebarGroup({ isAdmin: true, permissions: [] })?.id).toBe(SidebarMenuId.ADMIN_GROUP)
  })
})
