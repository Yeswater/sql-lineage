import { describe, it, expect } from 'vitest'
import {
  PermissionHubTab,
  PERMISSION_HUB_TAB_DEFAULT,
  parsePermissionHubTab,
  buildPermissionHubTabQuery
} from '../enums/permissionHubTab'

describe('permissionHubTab', () => {
  it('parsePermissionHubTab 非法值回退默认', () => {
    expect(parsePermissionHubTab(undefined)).toBe(PERMISSION_HUB_TAB_DEFAULT)
    expect(parsePermissionHubTab('invalid')).toBe(PERMISSION_HUB_TAB_DEFAULT)
  })

  it('parsePermissionHubTab 合法 Tab', () => {
    expect(parsePermissionHubTab(PermissionHubTab.MENUS)).toBe(PermissionHubTab.MENUS)
    expect(parsePermissionHubTab('roles')).toBe(PermissionHubTab.ROLES)
  })

  it('buildPermissionHubTabQuery 输出 tab 字段', () => {
    expect(buildPermissionHubTabQuery(PermissionHubTab.DEPTS)).toEqual({ tab: 'depts' })
  })
})
