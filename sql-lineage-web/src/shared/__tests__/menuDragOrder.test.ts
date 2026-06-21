import { describe, it, expect } from 'vitest'
import {
  buildMenuOrderPatches,
  getSortedSiblings,
  nextOrderNum,
  resolveDragSiblingOrder
} from '../menuDragOrder'
import type { SysMenu } from '@/api/system'

const sample: SysMenu[] = [
  { id: 1, parentId: 0, menuName: 'A', orderNum: 1, menuType: 'M' },
  { id: 2, parentId: 0, menuName: 'B', orderNum: 2, menuType: 'C' },
  { id: 3, parentId: 0, menuName: 'C', orderNum: 3, menuType: 'C' },
  { id: 4, parentId: 1, menuName: 'A1', orderNum: 1, menuType: 'C' }
]

describe('menuDragOrder', () => {
  it('同级按 orderNum 排序', () => {
    const siblings = getSortedSiblings(0, sample)
    expect(siblings.map((m) => m.id)).toEqual([1, 2, 3])
  })

  it('计算下一个排序号', () => {
    expect(nextOrderNum(0, sample)).toBe(4)
    expect(nextOrderNum(1, sample)).toBe(2)
  })

  it('同级拖拽后重算 orderNum', () => {
    const dragged = sample[2]
    const target = sample[0]
    const resolved = resolveDragSiblingOrder(dragged, target, sample)
    expect(resolved?.siblings.map((m) => m.id)).toEqual([3, 1, 2])
    const patches = buildMenuOrderPatches(dragged, 0, resolved!.siblings, sample)
    expect(patches).toEqual([
      { id: 3, orderNum: 1, parentId: 0 },
      { id: 1, orderNum: 2 },
      { id: 2, orderNum: 3 }
    ])
  })

  it('跨父级拖拽后新旧兄弟均重排', () => {
    const dragged = sample[1]
    const target = sample[3]
    const resolved = resolveDragSiblingOrder(dragged, target, sample)
    expect(resolved?.newParentId).toBe(1)
    expect(resolved?.siblings.map((m) => m.id)).toEqual([2, 4])
    const patches = buildMenuOrderPatches(dragged, 1, resolved!.siblings, sample)
    const byId = Object.fromEntries(patches.map((p) => [p.id, p]))
    expect(byId[2].orderNum).toBe(1)
    expect(byId[2].parentId).toBe(1)
    expect(byId[4].orderNum).toBe(2)
    expect(byId[1].orderNum).toBe(1)
    expect(byId[3].orderNum).toBe(2)
  })
})
