import { describe, it, expect } from 'vitest'
import {
  applyGlobalGraphDisplayFilters,
  collectUndirectedConnectedComponent,
  pruneGlobalGraphByEdgeTypes
} from '../browseLineageFilters'

describe('browseLineageFilters · 全局图谱展示策略', () => {
  const nodes = [
    { tableName: 'a', degree: 2 },
    { tableName: 'b', degree: 1 },
    { tableName: 'c', degree: 1 },
    { tableName: 'd', degree: 0 },
    { tableName: 'e', degree: 1 },
    { tableName: 'f', degree: 1 }
  ]
  const edges = [
    { sourceTable: 'a', targetTable: 'b', relationType: 'insert' },
    { sourceTable: 'b', targetTable: 'c', relationType: 'insert' },
    { sourceTable: 'e', targetTable: 'f', relationType: 'select' }
  ]

  it('默认隐藏无任何血缘边的孤立表', () => {
    const result = applyGlobalGraphDisplayFilters(nodes, edges, {
      showIsolatedNodes: false
    })
    expect(result.nodes.map(n => n.tableName).sort()).toEqual(['a', 'b', 'c', 'e', 'f'])
    expect(result.edges).toHaveLength(3)
  })

  it('开启开关后保留孤立表', () => {
    const result = applyGlobalGraphDisplayFilters(nodes, edges, {
      showIsolatedNodes: true
    })
    expect(result.nodes.map(n => n.tableName)).toContain('d')
  })

  it('锚点表仅保留同一无向连通分量', () => {
    const result = applyGlobalGraphDisplayFilters(nodes, edges, {
      showIsolatedNodes: true,
      anchorTable: 'a'
    })
    expect(result.nodes.map(n => n.tableName).sort()).toEqual(['a', 'b', 'c'])
    expect(result.edges).toHaveLength(2)
  })

  it('collectUndirectedConnectedComponent 无向遍历', () => {
    const component = collectUndirectedConnectedComponent('f', edges)
    expect([...component].sort()).toEqual(['e', 'f'])
  })

  it('边类型筛选后仍不保留孤立节点（US618 组合）', () => {
    const edgeFiltered = pruneGlobalGraphByEdgeTypes(nodes, edges, ['select'])
    const result = applyGlobalGraphDisplayFilters(edgeFiltered.nodes, edgeFiltered.edges, {
      showIsolatedNodes: false
    })
    expect(result.nodes.map(n => n.tableName).sort()).toEqual(['e', 'f'])
  })
})
