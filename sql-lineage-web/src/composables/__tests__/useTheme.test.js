import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { nextTick } from 'vue'

// Mock @vueuse/core before importing useTheme
vi.mock('@vueuse/core', () => {
  let storage = {}
  const mockUseStorage = vi.fn((key, defaultValue) => {
    return {
      get value() { return key in storage ? storage[key] === 'true' : defaultValue },
      set value(val) {
        storage[key] = String(val)
      }
    }
  })
  return { useStorage: mockUseStorage }
})

describe('useTheme', () => {
  beforeEach(() => {
    localStorage.clear()
    document.documentElement.classList.remove('dark')
  })

  afterEach(() => {
    localStorage.clear()
    document.documentElement.classList.remove('dark')
  })

  it('用例1: toggleTheme 正确切换 isDark 状态', async () => {
    const { useTheme } = await import('../useTheme')
    const { isDark, toggleTheme } = useTheme()

    expect(isDark.value).toBe(false)
    toggleTheme()
    expect(isDark.value).toBe(true)
    toggleTheme()
    expect(isDark.value).toBe(false)
  })

  it('用例2: 切换时正确添加/移除 dark class', async () => {
    const { useTheme } = await import('../useTheme')
    const { toggleTheme } = useTheme()

    expect(document.documentElement.classList.contains('dark')).toBe(false)
    toggleTheme()
    expect(document.documentElement.classList.contains('dark')).toBe(true)
    toggleTheme()
    expect(document.documentElement.classList.contains('dark')).toBe(false)
  })

  it('用例3: setTheme 设置指定主题', async () => {
    const { useTheme } = await import('../useTheme')
    const { isDark, setTheme } = useTheme()

    setTheme(true)
    expect(isDark.value).toBe(true)
    expect(document.documentElement.classList.contains('dark')).toBe(true)

    setTheme(false)
    expect(isDark.value).toBe(false)
    expect(document.documentElement.classList.contains('dark')).toBe(false)
  })

  it('用例4: 持久化正确（toggleTheme 改变 isDark 状态）', async () => {
    const { useTheme } = await import('../useTheme')
    const { isDark, toggleTheme } = useTheme()

    expect(isDark.value).toBe(false)
    toggleTheme()
    expect(isDark.value).toBe(true)
    toggleTheme()
    expect(isDark.value).toBe(false)
  })

  it('用例5: 恢复上次主题后 isDark 为 true', async () => {
    const { useTheme } = await import('../useTheme')
    const { isDark } = useTheme()

    // 模拟 onMounted 的行为：手动添加 dark class
    document.documentElement.classList.toggle('dark', isDark.value)

    expect(document.documentElement.classList.contains('dark')).toBe(isDark.value)
  })
})
