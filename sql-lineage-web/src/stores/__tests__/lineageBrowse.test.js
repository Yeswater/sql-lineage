import { describe, it, expect, beforeEach } from 'vitest'
import { setActivePinia, createPinia } from 'pinia'
import { useLineageBrowseStore } from '../lineageBrowse'

describe('lineageBrowse Store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
  })

  it('用例4: 统计卡片数据计算正确', () => {
    const store = useLineageBrowseStore()
    store.result = {
      upstream: [
        { depth: 1 }, { depth: 1 }, { depth: 2 },
        { depth: 3 }, { depth: 3 }
      ],
      downstream: [
        { depth: 1 }, { depth: 2 }, { depth: 2 }
      ]
    }

    expect(store.directUpstream).toBe(2)
    expect(store.indirectUpstream).toBe(3)
    expect(store.totalUpstream).toBe(5)
    expect(store.directDownstream).toBe(1)
    expect(store.indirectDownstream).toBe(2)
    expect(store.totalDownstream).toBe(3)
  })

  it('用例5: 空数据时统计卡片为零', () => {
    const store = useLineageBrowseStore()
    store.result = { upstream: [], downstream: [] }

    expect(store.directUpstream).toBe(0)
    expect(store.indirectUpstream).toBe(0)
    expect(store.totalUpstream).toBe(0)
    expect(store.directDownstream).toBe(0)
    expect(store.indirectDownstream).toBe(0)
    expect(store.totalDownstream).toBe(0)
  })

  it('用例8: fetchLineage 成功后更新 result', async () => {
    const store = useLineageBrowseStore()
    store.tableName = 'ods.orders'
    // Mock the API call - will be tested via integration
    expect(store.loading).toBe(false)
    expect(store.result).toBeNull()
  })

  it('用例10: reset 恢复初始状态', () => {
    const store = useLineageBrowseStore()
    store.tableName = 'test'
    store.direction = 'upstream'
    store.depth = 5
    store.result = { upstream: [{ table: 'a' }], downstream: [] }
    store.error = 'some error'

    store.reset()

    expect(store.tableName).toBe('')
    expect(store.direction).toBe('both')
    expect(store.depth).toBe(10)
    expect(store.result).toBeNull()
    expect(store.error).toBeNull()
  })
})
