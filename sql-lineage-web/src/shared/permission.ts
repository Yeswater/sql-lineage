import { useAuthStore } from '../stores/auth'

/**
 * 判断是否拥有指定权限（与 v-hasPermi 逻辑一致）
 *
 * @param required 权限标识或标识数组（满足其一即可）
 */
export function hasPermi(required: string | string[]): boolean {
  const auth = useAuthStore()
  if (auth.isAdmin) {
    return true
  }
  const list = Array.isArray(required) ? required : [required]
  return list.some((p) => auth.permissions.includes(p))
}
