import * as Icons from '@element-plus/icons-vue'
import type { Component } from 'vue'

/** Element Plus 图标英文名列表（排序） */
export const ELEMENT_PLUS_ICON_NAMES = Object.keys(Icons).sort()

/**
 * 按英文名解析 Element Plus 图标组件
 *
 * @param name 图标英文名，如 Setting
 */
export function resolveElementPlusIcon(name?: string | null): Component | null {
  if (!name?.trim()) {
    return null
  }
  const icon = (Icons as Record<string, Component>)[name.trim()]
  return icon || null
}
