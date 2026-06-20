import { ref, onMounted } from 'vue'
import { listSystemConfig } from '../api/systemConfig'

/** 系统设置页：加载配置项说明文案 */
export function useSettingsConfigDesc() {
  const configItems = ref<Array<{ configKey: string; description: string }>>([])

  onMounted(async () => {
    try {
      configItems.value = await listSystemConfig() || []
    } catch {
      configItems.value = []
    }
  })

  function desc(key: string) {
    return configItems.value.find(c => c.configKey === key)?.description || ''
  }

  return { configItems, desc }
}
