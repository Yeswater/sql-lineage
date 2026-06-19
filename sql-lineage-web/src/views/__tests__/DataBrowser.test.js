import { describe, it, expect, beforeEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import { createRouter, createWebHistory } from 'vue-router'

// We'll test the store logic rather than full component rendering
// since DataBrowser requires complex API mocking
describe('DataBrowser 页面', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('useLineageBrowseStore 应正确初始化', async () => {
    const { useLineageBrowseStore } = await import('../../stores/lineageBrowse')
    const store = useLineageBrowseStore()

    expect(store.tableName).toBe('')
    expect(store.direction).toBe('both')
    expect(store.depth).toBe(10)
    expect(store.loading).toBe(false)
    expect(store.result).toBeNull()
    expect(store.error).toBeNull()
  })

  it('统计卡片应正确分类 upstream/downstream', async () => {
    const { useLineageBrowseStore } = await import('../../stores/lineageBrowse')
    const store = useLineageBrowseStore()
    store.result = {
      upstream: [{ depth: 1, tableName: 'a' }, { depth: 1, tableName: 'b' }, { depth: 2, tableName: 'c' }],
      downstream: [{ depth: 1, tableName: 'd' }, { depth: 2, tableName: 'e' }]
    }

    expect(store.directUpstream).toBe(2)
    expect(store.indirectUpstream).toBe(1)
    expect(store.totalUpstream).toBe(3)
    expect(store.directDownstream).toBe(1)
    expect(store.indirectDownstream).toBe(1)
    expect(store.totalDownstream).toBe(2)
  })
})
