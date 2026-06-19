import { useStorage } from '@vueuse/core'
import { onMounted, watch } from 'vue'

/**
 * 主题管理 composable
 * 管理亮色/暗色模式切换，自动持久化到 localStorage
 */
export function useTheme() {
  /** 是否暗色模式，持久化到 localStorage key='theme' */
  const isDark = useStorage('theme', false)

  /**
   * 切换主题
   */
  function toggleTheme() {
    isDark.value = !isDark.value
    document.documentElement.classList.toggle('dark', isDark.value)
  }

  /**
   * 设置指定主题
   * @param {boolean} dark - true 为暗色，false 为亮色
   */
  function setTheme(dark) {
    isDark.value = dark
    document.documentElement.classList.toggle('dark', dark)
  }

  // 初始化：恢复上次主题
  onMounted(() => {
    document.documentElement.classList.toggle('dark', isDark.value)
  })

  // 监听 isDark 变化自动同步 class（跨标签页同步）
  watch(isDark, (val) => {
    document.documentElement.classList.toggle('dark', val)
  })

  return { isDark, toggleTheme, setTheme }
}
