<!--
  @deprecated 请使用 LineageGraphG6（AntV G6）。本组件保留供参考，不再新增引用。
-->
<template>
  <div>
    <div ref="container" class="lineage-graph" :style="{ width: '100%', height: height + 'px' }">
      <div v-if="!nodes.length" class="empty-hint">
        <el-empty description="暂无血缘数据" />
      </div>
    </div>
    <!-- 置信度图例 -->
    <div v-if="nodes.length" class="confidence-legend">
      <span style="font-size: 11px; color: #909399; margin-right: 8px">置信度：</span>
      <el-tag v-for="c in confidenceColors" :key="c.label"
        :style="{ backgroundColor: c.color, color: '#fff', border: 'none', marginRight: '6px' }"
        size="small">{{ c.label }}</el-tag>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { select, zoom } from 'd3'
import { ElMessage } from 'element-plus'
import { CONFIDENCE_COLORS } from '../shared/constants'
import { confidenceLegendItems } from '../shared/utils'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  relations: { type: Array, default: () => [] },
  /** 基线元数据节点（IngestedTable），以不同样式渲染 */
  baselineNodes: { type: Array, default: () => [] },
  height: { type: Number, default: 600 }
})

const container = ref(null)

// ---- 持久引用 ----
let svgSelection = null       // d3 selection of <svg>
let mainGroup = null          // <g> under svg (zoom target)
let resizeObserver = null
let resizeTimer = null
let renderTimer = null       // watch 防抖定时器

// ---- 常量 ----
const PADDING = 60
const NODE_WIDTH = 180
const NODE_HEIGHT = 36
const ROW_GAP = 20
const MAX_VISIBLE_COLS = 5  // 节点列列表最多显示行数，超过截断
const COL_TRUNCATION_KEY = '__TRUNCATED__' // 截断标记
const COL_ROW_HEIGHT = 16   // 每行列高
const COL_EXTRA_PADDING = 12 // 列区域额外内边距
const ALIAS_ROW_HEIGHT = 14  // 别名行高
const TABLE_NAME_Y = 14      // 表名基线 Y

/**
 * 计算节点内垂直分区（表名 / 别名 / 列列表），避免文字堆叠
 */
function getNodeLayoutMetrics(n) {
  const hasAlias = Boolean(n.alias && n.alias !== n.tableName)
  const colRowCount = n.columns.length > 0
    ? Math.min(n.columns.length, MAX_VISIBLE_COLS) + (n.columns.length > MAX_VISIBLE_COLS ? 1 : 0)
    : 0

  const tableNameY = TABLE_NAME_Y
  const aliasY = tableNameY + ALIAS_ROW_HEIGHT
  const columnsStartY = hasAlias ? aliasY + 10 : tableNameY + 12
  const columnsHeight = colRowCount > 0 ? colRowCount * COL_ROW_HEIGHT + COL_EXTRA_PADDING : 0
  const bottomPadding = colRowCount > 0 ? 4 : (hasAlias ? 6 : 0)
  const renderHeight = Math.max(NODE_HEIGHT, columnsStartY + columnsHeight + bottomPadding)

  return { hasAlias, tableNameY, aliasY, columnsStartY, renderHeight }
}

// ---- 颜色和样式缓存（减少 each 循环中重复构建） ----
const COLOR_CACHE = new Map()
const STYLE_CACHE = new Map()

// ---- 缓存的上次布局结果 ----
let cachedLayout = { nodes: [], links: [] }

/**
 * 解析基线节点的 columns 字段：可能是 JSON 数组或逗号分隔
 */
function parseBaselineColumns(columnsStr) {
  if (!columnsStr) return []
  const trimmed = columnsStr.trim()
  if (trimmed.startsWith('[')) {
    try {
      const parsed = JSON.parse(trimmed)
      return (parsed || []).map(c => c.name || '').filter(Boolean)
    } catch {
      return []
    }
  }
  return trimmed.split(',').map(c => c.trim()).filter(Boolean)
}

/**
 * 将基线节点转为图谱节点格式
 */
function baselineToGraphNode(item) {
  return {
    id: item.tableName,
    tableName: item.tableName,
    alias: item.alias || '',
    nodeType: 'baseline',
    tableType: (item.tableType || 'TABLE').toUpperCase(),
    columns: parseBaselineColumns(item.columns),
    _isBaseline: true
  }
}

/**
 * 合并输入数据，生成去重的图节点和边
 */
function buildGraphData() {
  const analysisNodes = props.nodes || []
  const rawBaselineNodes = props.baselineNodes || []
  const baselineGraphNodes = rawBaselineNodes.map(baselineToGraphNode)

  if (!analysisNodes.length && !baselineGraphNodes.length) {
    cachedLayout = { nodes: [], links: [] }
    return cachedLayout
  }

  const nodeMap = new Map()
  const graphNodes = []
  const graphLinks = []

  analysisNodes.forEach(n => {
    const baseId = n.alias || n.tableName
    const lookupKey = baseId + '::' + n.nodeType
    if (!nodeMap.has(lookupKey)) {
      nodeMap.set(lookupKey, {
        id: baseId,
        tableName: n.tableName,
        alias: n.alias,
        nodeType: n.nodeType,
        columns: n.columns ? n.columns.split(',').map(c => c.trim()).filter(Boolean) : []
      })
      graphNodes.push(nodeMap.get(lookupKey))
    }
  })

  baselineGraphNodes.forEach(n => {
    const lookupKey = n.id + '::baseline'
    if (!nodeMap.has(lookupKey)) {
      nodeMap.set(lookupKey, {
        id: n.id,
        tableName: n.tableName,
        alias: n.alias,
        nodeType: 'baseline',
        tableType: n.tableType,
        columns: n.columns,
        _isBaseline: true
      })
      graphNodes.push(nodeMap.get(lookupKey))
    }
  })

  props.relations.forEach(r => {
    const sid = r.sourceTable + '::source'
    const tid = r.targetTable + '::target'
    if (nodeMap.has(sid) && nodeMap.has(tid)) {
      const s = nodeMap.get(sid)
      const t = nodeMap.get(tid)
      graphLinks.push({
        sourceNode: s,
        targetNode: t,
        sourceColumn: r.sourceColumn,
        targetColumn: r.targetColumn,
        relationType: r.relationType,
        confidence: r.confidence,
        parseSource: r.parseSource
      })
    }
  })

  cachedLayout = { nodes: graphNodes, links: graphLinks }
  return cachedLayout
}

/**
 * 布局计算：根据容器宽高计算所有节点位置
 */
function computeLayout(width, height) {
  const { nodes: graphNodes } = cachedLayout
  if (!graphNodes.length) return

  // 为每个节点计算动态高度（表名 + 别名 + 列列表）
  graphNodes.forEach(n => {
    const metrics = getNodeLayoutMetrics(n)
    n._layout = metrics
    n._renderHeight = metrics.renderHeight
  })

  const sourceNodes = graphNodes.filter(n => n.nodeType === 'source')
  const targetNodes = graphNodes.filter(n => n.nodeType === 'target')
  const baselineNodesOnly = graphNodes.filter(n => n.nodeType === 'baseline')

  const colWidth = width / 3
  const allHeights = graphNodes.map(n => n._renderHeight)
  const maxHeight = Math.max(...allHeights, 1)
  const maxRows = Math.max(sourceNodes.length, targetNodes.length, baselineNodesOnly.length, 1)
  const rowHeight = Math.max(maxHeight + ROW_GAP, (height - PADDING * 2) / maxRows)

  sourceNodes.forEach((n, i) => {
    n.x = colWidth * 0.5 + PADDING
    n.y = PADDING + i * rowHeight + rowHeight / 2
    n.fx = n.x
  })
  targetNodes.forEach((n, i) => {
    n.x = colWidth * 2.0
    n.y = PADDING + i * rowHeight + rowHeight / 2
    n.fx = n.x
  })
  baselineNodesOnly.forEach((n, i) => {
    n.x = PADDING
    n.y = PADDING + i * rowHeight + rowHeight / 2
    n.fx = n.x
  })
}

// ---- 颜色映射 ----

const confidenceColors = confidenceLegendItems()

/**
 * 根据置信度值获取对应颜色
 */
function getConfidenceColor(confidence) {
  return CONFIDENCE_COLORS[confidence] || null
}

function getRelationColor(type) {
  if (COLOR_CACHE.has(type)) return COLOR_CACHE.get(type)
  const colors = {
    select: '#1565c0',
    join: '#e65100',
    where: '#6a1b9a',
    insert: '#2e7d32',
    update: '#c62828',
    delete: '#d84315',
    expression: '#00838f'
  }
  const color = colors[type] || '#78909c'
  COLOR_CACHE.set(type, color)
  return color
}

/**
 * 获取节点样式
 */
function getNodeStyle(n) {
  const key = n.nodeType + '|' + (n.tableType || '')
  if (STYLE_CACHE.has(key)) return STYLE_CACHE.get(key)

  const isBaseline = n.nodeType === 'baseline'
  const isSource = n.nodeType === 'source'
  let style

  if (isBaseline) {
    const isView = n.tableType === 'VIEW' || n.tableType === 'MATERIALIZED_VIEW'
    style = {
      bgColor: isView ? '#fff8e1' : '#f3e5f5',
      borderColor: isView ? '#f57f17' : '#7b1fa2',
      textColor: isView ? '#e65100' : '#4a148c',
      strokeDasharray: isView ? '5,3' : 'none'
    }
  } else if (isSource) {
    style = { bgColor: '#e3f2fd', borderColor: '#1565c0', textColor: '#0d47a1', strokeDasharray: 'none' }
  } else {
    style = { bgColor: '#e8f5e9', borderColor: '#2e7d32', textColor: '#1b5e20', strokeDasharray: 'none' }
  }

  STYLE_CACHE.set(key, style)
  return style
}

// ---- 动态关系类型列表（用于 markers） ----
let lastRelationTypes = []

/**
 * 初始化或更新 SVG 画布（仅创建一次）
 */
function ensureSvg(width, height) {
  if (svgSelection) return

  const el = container.value
  if (!el) return

  svgSelection = select(el)
    .append('svg')
    .attr('width', width)
    .attr('height', height)
    .style('background', '#f8f9fa')

  mainGroup = svgSelection.append('g')

  svgSelection.call(zoom()
    .scaleExtent([0.3, 3])
    .on('zoom', (e) => mainGroup.attr('transform', e.transform))
  )
}

/**
 * 更新 markers（只在关系类型列表变化时执行）
 */
function updateMarkers() {
  const types = [...new Set(props.relations.map(r => r.relationType || 'default'))]
  const same = types.length === lastRelationTypes.length &&
    types.every((t, i) => t === lastRelationTypes[i])
  if (same) return

  lastRelationTypes = types

  let defs = svgSelection.select('defs')
  if (defs.empty()) {
    defs = svgSelection.insert('defs', ':first-child')
  } else {
    defs.selectAll('marker').remove()
  }

  types.forEach(type => {
    defs.append('marker')
      .attr('id', `arrow-${type}`)
      .attr('viewBox', '0 -5 10 10')
      .attr('refX', 10)
      .attr('refY', 0)
      .attr('markerWidth', 8)
      .attr('markerHeight', 8)
      .attr('orient', 'auto')
      .append('path')
      .attr('d', 'M0,-5L10,0L0,5')
      .attr('fill', getRelationColor(type))
  })
}

/**
 * 渲染图谱：使用 d3 数据驱动模式（enter/update/exit）
 */
function renderGraph() {
  if (!container.value) return

  const el = container.value
  const width = el.clientWidth || 1000
  const height = props.height

  const { nodes: graphNodes, links: graphLinks } = buildGraphData()

  // 清理空状态
  const emptyHint = el.querySelector('.empty-hint')
  if (!graphNodes.length) {
    if (svgSelection) {
      svgSelection.remove()
      svgSelection = null
      mainGroup = null
    }
    return
  }

  // 首次创建 SVG
  ensureSvg(width, height)

  // 更新 SVG 尺寸
  svgSelection.attr('width', width).attr('height', height)

  // 计算布局
  computeLayout(width, height)

  // 更新 markers（只在类型变化时）
  updateMarkers()

  // ---- 渲染边（links）- 统一数据驱动 ----
  const linkKeyFn = d => `${d.sourceNode.id}_${d.targetNode.id}_${d.sourceColumn || ''}_${d.targetColumn || ''}`
  let linkGroup = mainGroup.select('g.links')
  if (linkGroup.empty()) {
    linkGroup = mainGroup.append('g').attr('class', 'links')
  }
  renderLinkElements(linkGroup, graphLinks, linkKeyFn)

  // ---- 渲染节点 ----
  const nodeKeyFn = d => d.id + '::' + d.nodeType
  let nodeGroup = mainGroup.select('g.nodes')
  if (nodeGroup.empty()) {
    nodeGroup = mainGroup.append('g').attr('class', 'nodes')
  }
  renderNodeElements(nodeGroup, graphNodes, nodeKeyFn)
}

/**
 * 渲染边 enter/update/exit，使用原生 DOM API 避免 select 开销
 */
function renderLinkElements(linkGroup, graphLinks, keyFn) {
  const linkUpdate = linkGroup.selectAll('g.link-item').data(graphLinks, keyFn)

  const linkEnter = linkUpdate.enter().append('g').attr('class', 'link-item')
  linkEnter.append('path')
  linkEnter.append('text')

  linkUpdate.exit().remove()

  const linkMerge = linkEnter.merge(linkUpdate)
  // 用原生 DOM API 代替 select(this).select('xxx')

  // ---- 按源目标对分组计数，给每条边分配偏移索引 ----
  const pairCounts = new Map()
  graphLinks.forEach(l => {
    const pk = `${l.sourceNode.id}_${l.targetNode.id}`
    pairCounts.set(pk, (pairCounts.get(pk) || 0) + 1)
  })
  const pairCurrent = new Map()
  graphLinks.forEach(l => {
    const pk = `${l.sourceNode.id}_${l.targetNode.id}`
    const cnt = pairCounts.get(pk)
    const order = pairCurrent.get(pk) || 0
    l._pairCount = cnt
    l._pairOrder = order
    pairCurrent.set(pk, order + 1)
  })

  linkMerge.each(function(d) {
    const source = d.sourceNode
    const target = d.targetNode
    const x1 = source.x + NODE_WIDTH / 2
    const y1 = source.y
    const x2 = target.x - NODE_WIDTH / 2
    const y2 = target.y
    const mx = (x1 + x2) / 2
    const my = (y1 + y2) / 2 - 8
    const color = getRelationColor(d.relationType)
    // 如果有置信度信息，则使用置信度颜色（边颜色的置信度感知）
    const edgeColor = d.confidence ? (getConfidenceColor(d.confidence) || color) : color
    const label = d.sourceColumn ? `${d.sourceColumn} → ${d.targetColumn || '?'}` : ''

    // 同一源目标对的多条边，垂直错开标签位置
    const spread = Math.max(1, d._pairCount - 1)
    const labelOffset = (d._pairOrder - spread / 2) * 14

    // 直接操作 DOM 节点，避免创建 d3 selection
    const pathEl = this.querySelector('path')
    pathEl.setAttribute('d', `M${x1},${y1} C${mx},${y1} ${mx},${y2} ${x2},${y2}`)
    pathEl.setAttribute('fill', 'none')
    pathEl.setAttribute('stroke', edgeColor)
    pathEl.setAttribute('stroke-width', '1.5')
    pathEl.setAttribute('stroke-opacity', '0.6')
    pathEl.setAttribute('marker-end', `url(#arrow-${d.relationType || 'default'})`)

    const textEl = this.querySelector('text')
    textEl.setAttribute('x', mx)
    textEl.setAttribute('y', my + labelOffset)
    textEl.setAttribute('text-anchor', 'middle')
    textEl.setAttribute('font-size', '10')
    textEl.setAttribute('fill', edgeColor)
    textEl.setAttribute('opacity', '0.8')
    textEl.textContent = label
  })
}

/**
 * 渲染节点 enter/update/exit，列列表和别名使用 data join
 */
function renderNodeElements(nodeGroup, graphNodes, keyFn) {
  const nodeUpdate = nodeGroup.selectAll('g.node-item').data(graphNodes, keyFn)

  const nodeEnter = nodeUpdate.enter().append('g').attr('class', 'node-item')
  nodeEnter.append('title')
  nodeEnter.append('rect')
  nodeEnter.append('text').attr('class', 'node-label')

  nodeUpdate.exit().remove()

  const nodeMerge = nodeEnter.merge(nodeUpdate)
  nodeMerge.each(function(n) {
    const el = this
    const style = getNodeStyle(n)
    const layout = n._layout || getNodeLayoutMetrics(n)
    const rh = layout.renderHeight
    const tx = n.x - NODE_WIDTH / 2
    const ty = n.y - rh / 2

    // transform 和 cursor 用 setAttribute 直接设置
    el.setAttribute('transform', `translate(${tx}, ${ty})`)
    el.style.cursor = 'pointer'

    // title - tooltip（列过多时显示摘要）
    const maxTooltipCols = 20
    const colText = n.columns.length
      ? `列(${n.columns.length}): ${n.columns.slice(0, maxTooltipCols).join(', ')}${n.columns.length > maxTooltipCols ? '...' : ''}`
      : '无列信息'
    const typeLabel = n.nodeType === 'baseline' ? `基线-${n.tableType || 'TABLE'}` : n.nodeType
    const titleEl = el.querySelector('title')
    titleEl.textContent = `${n.tableName}${n.alias ? ` (${n.alias})` : ''}\n类型: ${typeLabel}\n${colText}`

    // rect
    const rectEl = el.querySelector('rect')
    rectEl.setAttribute('width', NODE_WIDTH)
    rectEl.setAttribute('height', rh)
    rectEl.setAttribute('rx', '6')
    rectEl.setAttribute('ry', '6')
    rectEl.setAttribute('fill', style.bgColor)
    rectEl.setAttribute('stroke', style.borderColor)
    rectEl.setAttribute('stroke-width', '2')
    rectEl.setAttribute('stroke-dasharray', style.strokeDasharray)

    // 主标签（表名，固定于头部区域）
    const labelEl = el.querySelector('text.node-label')
    labelEl.setAttribute('x', NODE_WIDTH / 2)
    labelEl.setAttribute('y', layout.tableNameY)
    labelEl.setAttribute('text-anchor', 'middle')
    labelEl.setAttribute('dominant-baseline', 'middle')
    labelEl.setAttribute('font-size', layout.hasAlias ? '12' : '13')
    labelEl.setAttribute('font-weight', '600')
    labelEl.setAttribute('fill', style.textColor)
    labelEl.textContent = n.tableName

    // 别名（位于表名下方独立行）
    const aliasData = layout.hasAlias ? [n.alias] : []
    const aliasSel = select(el).selectAll('text.alias-label').data(aliasData, d => d)
    aliasSel.exit().remove()
    const aliasEnter = aliasSel.enter().append('text').attr('class', 'alias-label')
      .attr('x', NODE_WIDTH / 2)
      .attr('text-anchor', 'middle')
      .attr('font-size', '10')
      .attr('fill', '#666')
    aliasEnter.merge(aliasSel)
      .attr('y', layout.aliasY)
      .text(d => `AS ${d}`)

    // 列列表（位于别名/表名下方独立区域）
    const visibleCols = n.columns.slice(0, MAX_VISIBLE_COLS)
    const showMore = n.columns.length > MAX_VISIBLE_COLS
    const colData = showMore ? [...visibleCols, COL_TRUNCATION_KEY] : visibleCols
    let colGroup = select(el).select('g.columns-group')
    const colEmpty = colGroup.empty()
    if (colEmpty) {
      colGroup = select(el).append('g').attr('class', 'columns-group')
    }
    if (colData.length > 0) {
      let skipColRebuild = false
      if (!colEmpty) {
        const existingTexts = colGroup.selectAll('text').size()
        if (existingTexts === colData.length) {
          colGroup.attr('transform', `translate(0, ${layout.columnsStartY})`)
          const firstText = colGroup.select('text').text()
          const firstNew = colData[0] === COL_TRUNCATION_KEY ? '...' : colData[0]
          if (firstText === firstNew) {
            skipColRebuild = true
          }
        }
      }
      if (!skipColRebuild) {
        colGroup.selectAll('text').remove()
        colGroup.attr('transform', `translate(0, ${layout.columnsStartY})`)
        colData.forEach((col, ci) => {
          const isTruncation = col === COL_TRUNCATION_KEY
          colGroup.append('text')
            .attr('x', NODE_WIDTH / 2)
            .attr('y', ci * COL_ROW_HEIGHT + 12)
            .attr('text-anchor', 'middle')
            .attr('font-size', isTruncation ? '11' : '10')
            .attr('fill', isTruncation ? '#ff6f00' : '#888')
            .attr('font-weight', isTruncation ? 'bold' : 'normal')
            .text(isTruncation ? `...等${n.columns.length - MAX_VISIBLE_COLS}列` : col)
        })
      }
    } else {
      colGroup.remove()
    }
  })
}

// ---- Resize 处理 ----
function setupResizeObserver() {
  if (!container.value || typeof ResizeObserver === 'undefined') return

  resizeObserver = new ResizeObserver(() => {
    if (resizeTimer) cancelAnimationFrame(resizeTimer)
    resizeTimer = requestAnimationFrame(() => {
      if (!cachedLayout.nodes.length) return
      const el = container.value
      if (!el) return
      const width = el.clientWidth || 1000
      computeLayout(width, props.height)
      // 重用现有 SVG，只更新节点/边的位置
      if (!svgSelection || !mainGroup) return
      svgSelection.attr('width', width)
      updateNodePositions()
      // 更新边位置
      updateLinkPositions()
    })
  })
  resizeObserver.observe(container.value)
}

/**
 * 只更新边的路径和文字位置（不重建 DOM），用于 resize
 */
function updateLinkPositions() {
  const linkGroup = mainGroup.select('g.links')
  if (linkGroup.empty()) return

  linkGroup.selectAll('g.link-item').each(function(d) {
    const source = d.sourceNode
    const target = d.targetNode
    if (!source || !target) return

    const x1 = source.x + NODE_WIDTH / 2
    const y1 = source.y
    const x2 = target.x - NODE_WIDTH / 2
    const y2 = target.y
    const mx = (x1 + x2) / 2
    const my = (y1 + y2) / 2 - 8

    // 同一源目标对的多条边，垂直错开标签位置
    const spread = Math.max(1, (d._pairCount || 1) - 1)
    const labelOffset = ((d._pairOrder || 0) - spread / 2) * 14

    const pathEl = this.querySelector('path')
    pathEl.setAttribute('d', `M${x1},${y1} C${mx},${y1} ${mx},${y2} ${x2},${y2}`)

    const textEl = this.querySelector('text')
    textEl.setAttribute('x', mx)
    textEl.setAttribute('y', my + labelOffset)
  })
}

/**
 * 只更新节点位置（不重建 DOM），用于 resize
 */
function updateNodePositions() {
  const nodeGroup = mainGroup.select('g.nodes')
  if (nodeGroup.empty()) return

  nodeGroup.selectAll('g.node-item').each(function(d) {
    const el = this
    const layout = d._layout || getNodeLayoutMetrics(d)
    const rh = layout.renderHeight
    el.setAttribute('transform', `translate(${d.x - NODE_WIDTH / 2}, ${d.y - rh / 2})`)
  })
}

/**
 * 完整刷新：从布局到渲染全量更新
 */
function fullRefresh() {
  requestAnimationFrame(() => {
    renderGraph()
  })
}

onMounted(() => {
  nextTick(() => {
    renderGraph()
    setupResizeObserver()
  })
})

onBeforeUnmount(() => {
  if (resizeTimer) cancelAnimationFrame(resizeTimer)
  if (renderTimer) clearTimeout(renderTimer)
  if (resizeObserver) {
    resizeObserver.disconnect()
    resizeObserver = null
  }
  if (svgSelection) {
    svgSelection.remove()
    svgSelection = null
    mainGroup = null
  }
})

// watch 带防抖：避免 props 快速连续变化（如路由切换）导致多次渲染
watch(() => JSON.stringify([props.nodes, props.relations, props.baselineNodes]), () => {
  if (renderTimer) clearTimeout(renderTimer)
  renderTimer = setTimeout(() => {
    renderTimer = null
    fullRefresh()
  }, 16) // ~1 帧延迟，合并同一帧内的多次变更
})

// ---- 导出功能保持不变 ----

/**
 * 导出为 SVG 文件
 */
function exportSvg(filename = 'lineage-graph.svg') {
  const svgEl = container.value?.querySelector('svg')
  if (!svgEl) {
    ElMessage.warning('图谱尚未渲染')
    return
  }

  const clone = svgEl.cloneNode(true)
  clone.setAttribute('xmlns', 'http://www.w3.org/2000/svg')
  clone.setAttribute('xmlns:xlink', 'http://www.w3.org/1999/xlink')

  const serializer = new XMLSerializer()
  const svgString = serializer.serializeToString(clone)

  const blob = new Blob([
    '<?xml version="1.0" encoding="UTF-8"?>\n',
    '<!DOCTYPE svg PUBLIC "-//W3C//DTD SVG 1.1//EN" ',
    '"http://www.w3.org/Graphics/SVG/1.1/DTD/svg11.dtd">\n',
    svgString
  ], { type: 'image/svg+xml;charset=utf-8' })

  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
  URL.revokeObjectURL(url)
}

/**
 * 导出为 PNG Blob（2x 高清，嵌入 Excel 用）
 */
function exportAsImageBlob() {
  const svgEl = container.value?.querySelector('svg')
  if (!svgEl) return Promise.reject(new Error('SVG 未渲染'))

  const clone = svgEl.cloneNode(true)
  clone.setAttribute('xmlns', 'http://www.w3.org/2000/svg')
  const svgData = new XMLSerializer().serializeToString(clone)

  return new Promise((resolve, reject) => {
    try {
      const canvas = document.createElement('canvas')
      const rect = svgEl.getBoundingClientRect()
      const w = Math.max(rect.width, 600)
      const h = Math.max(rect.height, 400)
      canvas.width = w * 2
      canvas.height = h * 2
      const ctx = canvas.getContext('2d')
      ctx.scale(2, 2)

      const img = new Image()
      const blob = new Blob([svgData], { type: 'image/svg+xml;charset=utf-8' })
      const url = URL.createObjectURL(blob)
      img.onload = () => {
        ctx.fillStyle = '#ffffff'
        ctx.fillRect(0, 0, canvas.width, canvas.height)
        ctx.drawImage(img, 0, 0, w, h)
        URL.revokeObjectURL(url)
        canvas.toBlob((pngBlob) => {
          if (pngBlob) resolve(pngBlob)
          else reject(new Error('Canvas toBlob 失败'))
        }, 'image/png')
      }
      img.onerror = () => {
        URL.revokeObjectURL(url)
        reject(new Error('SVG 图片加载失败'))
      }
      img.src = url
    } catch (e) {
      reject(e)
    }
  })
}

defineExpose({ exportSvg, exportAsImageBlob })
</script>

<style scoped>
.lineage-graph {
  border: 1px solid #e0e0e0;
  border-radius: 8px;
  overflow: hidden;
  position: relative;
  contain: layout style paint;
}
.lineage-graph svg {
  display: block;
  will-change: transform;
}
.lineage-graph g.nodes,
.lineage-graph g.links {
  will-change: transform;
}
.empty-hint {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
}
.confidence-legend {
  display: flex;
  align-items: center;
  padding: 8px 12px;
  background: #fafafa;
  border: 1px solid #e0e0e0;
  border-top: none;
  border-radius: 0 0 8px 8px;
  flex-wrap: wrap;
}
</style>
