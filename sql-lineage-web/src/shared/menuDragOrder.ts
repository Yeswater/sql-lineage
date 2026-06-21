/**
 * 菜单树拖拽与排序工具
 */
import type { SysMenu } from '@/api/system'

/**
 * 取同一父级下的兄弟节点（按 orderNum 排序）
 *
 * @param parentId 父菜单 ID
 * @param all 扁平菜单列表
 */
export function getSortedSiblings(parentId: number, all: SysMenu[]): SysMenu[] {
  return all
    .filter((m) => (m.parentId ?? 0) === parentId)
    .sort((a, b) => (a.orderNum ?? 0) - (b.orderNum ?? 0))
}

/**
 * 收集树中所有节点为 flat 列表
 *
 * @param nodes 树形根节点
 */
export function flattenMenuTree(nodes: SysMenu[]): SysMenu[] {
  const result: SysMenu[] = []
  function walk(list: SysMenu[]) {
    for (const node of list) {
      result.push(node)
      if (node.children?.length) {
        walk(node.children)
      }
    }
  }
  walk(nodes)
  return result
}

/**
 * 计算指定父级下下一个排序号
 *
 * @param parentId 父菜单 ID
 * @param all 扁平菜单列表
 */
export function nextOrderNum(parentId: number, all: SysMenu[]): number {
  const siblings = getSortedSiblings(parentId, all)
  if (!siblings.length) {
    return 1
  }
  const max = Math.max(...siblings.map((m) => m.orderNum ?? 0))
  return max + 1
}

/** 拖拽后待持久化的补丁 */
export interface MenuOrderPatch {
  /** 菜单 ID */
  id: number
  /** 排序号 */
  orderNum: number
  /** 父菜单 ID（仅变更层级时传入） */
  parentId?: number
}

/**
 * 根据拖拽结果生成排序补丁（含原父级兄弟重排）
 *
 * @param dragged 被拖节点
 * @param newParentId 新父级 ID
 * @param orderedSiblings 新父级下已排好序的兄弟列表（含 dragged）
 * @param all 全量扁平列表
 */
export function buildMenuOrderPatches(
  dragged: SysMenu,
  newParentId: number,
  orderedSiblings: SysMenu[],
  all: SysMenu[]
): MenuOrderPatch[] {
  const oldParentId = dragged.parentId ?? 0
  const patchMap = new Map<number, MenuOrderPatch>()

  orderedSiblings.forEach((node, index) => {
    const patch: MenuOrderPatch = {
      id: node.id!,
      orderNum: index + 1
    }
    if (node.id === dragged.id) {
      patch.parentId = newParentId
    }
    patchMap.set(patch.id, patch)
  })

  if (oldParentId !== newParentId) {
    const oldSiblings = getSortedSiblings(oldParentId, all).filter((m) => m.id !== dragged.id)
    oldSiblings.forEach((node, index) => {
      patchMap.set(node.id!, {
        id: node.id!,
        orderNum: index + 1
      })
    })
  }

  return Array.from(patchMap.values())
}

/**
 * 判断 nodeId 是否为 ancestorId 的子孙节点
 *
 * @param ancestorId 祖先 ID
 * @param nodeId 待检节点 ID
 * @param all 扁平菜单列表
 */
export function isMenuDescendant(ancestorId: number, nodeId: number, all: SysMenu[]): boolean {
  const byId = new Map(all.filter((m) => m.id != null).map((m) => [m.id!, m]))
  let current = byId.get(nodeId)
  while (current?.parentId && current.parentId !== 0) {
    if (current.parentId === ancestorId) {
      return true
    }
    current = byId.get(current.parentId)
  }
  return false
}

/**
 * 计算拖拽落点后的兄弟顺序
 *
 * @param dragged 被拖节点
 * @param target 目标节点
 * @param all 扁平菜单列表
 */
export function resolveDragSiblingOrder(
  dragged: SysMenu,
  target: SysMenu,
  all: SysMenu[]
): { newParentId: number; siblings: SysMenu[] } | null {
  const draggedParentId = dragged.parentId ?? 0
  const targetParentId = target.parentId ?? 0

  if (draggedParentId === targetParentId) {
    const siblings = getSortedSiblings(draggedParentId, all)
    const fromIdx = siblings.findIndex((m) => m.id === dragged.id)
    const toIdx = siblings.findIndex((m) => m.id === target.id)
    if (fromIdx < 0 || toIdx < 0) {
      return null
    }
    const next = [...siblings]
    const [item] = next.splice(fromIdx, 1)
    next.splice(toIdx, 0, item)
    return { newParentId: targetParentId, siblings: next }
  }

  if (target.menuType === 'M') {
    const newParentId = target.id!
    const siblings = getSortedSiblings(newParentId, all).filter((m) => m.id !== dragged.id)
    siblings.push(dragged)
    return { newParentId, siblings }
  }

  const newParentId = targetParentId
  const siblings = getSortedSiblings(newParentId, all).filter((m) => m.id !== dragged.id)
  const insertIdx = siblings.findIndex((m) => m.id === target.id)
  siblings.splice(insertIdx >= 0 ? insertIdx : siblings.length, 0, dragged)
  return { newParentId, siblings }
}
