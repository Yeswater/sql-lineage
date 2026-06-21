import type { App, Directive } from 'vue'
import { useAuthStore } from '../stores/auth'

/**
 * 权限指令：v-hasPermi="['system:user:add']"
 * 无权限时移除 DOM 节点
 */
const hasPermi: Directive<HTMLElement, string | string[]> = {
  mounted(el, binding) {
    const { value } = binding
    const auth = useAuthStore()
    const perms = auth.permissions

    if (!value) {
      throw new Error('v-hasPermi 需要权限标识，如 v-hasPermi="[\'system:user:add\']"')
    }

    const required = Array.isArray(value) ? value : [value]
    const has = auth.isAdmin || required.some((p) => perms.includes(p))

    if (!has && el.parentNode) {
      el.parentNode.removeChild(el)
    }
  }
}

/** 注册 v-hasPermi 指令 */
export function setupHasPermi(app: App) {
  app.directive('hasPermi', hasPermi)
}

export default hasPermi
