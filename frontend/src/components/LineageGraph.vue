<template>
  <div ref="container" class="lineage-graph" :style="{ width: '100%', height: height + 'px' }">
    <div v-if="!nodes.length" class="empty-hint">
      <el-empty description="暂无血缘数据" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import * as d3 from 'd3'
import { ElMessage } from 'element-plus'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  relations: { type: Array, default: () => [] },
  height: { type: Number, default: 600 }
})

const container = ref(null)
let resizeObserver = null

function renderGraph() {
  if (!container.value || !props.nodes.length) return

  const el = container.value
  const width = el.clientWidth || 1000
  const height = props.height
  el.innerHTML = ''

  const svg = d3.select(el)
    .append('svg')
    .attr('width', width)
    .attr('height', height)
    .style('background', '#f8f9fa')

  // zoom & pan
  const g = svg.append('g')
  svg.call(d3.zoom()
    .scaleExtent([0.3, 3])
    .on('zoom', (e) => g.attr('transform', e.transform))
  )

  // Build graph data
  const nodeMap = new Map()
  const graphNodes = []
  const graphLinks = []

  props.nodes.forEach(n => {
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
        relationType: r.relationType
      })
    }
  })

  if (!graphNodes.length) return

  // Layout: calculate dynamic positions based on actual container width
  const padding = 60
  const nodeWidth = 180
  const nodeHeight = 36
  const sourceNodes = graphNodes.filter(n => n.nodeType === 'source')
  const targetNodes = graphNodes.filter(n => n.nodeType !== 'source')

  const colWidth = width / 3
  const rowHeight = Math.max(nodeHeight + 20, (height - padding * 2) / Math.max(sourceNodes.length, targetNodes.length, 1))

  sourceNodes.forEach((n, i) => {
    n.x = colWidth * 0.5 + padding
    n.y = padding + i * rowHeight + rowHeight / 2
    n.fx = n.x
  })
  targetNodes.forEach((n, i) => {
    n.x = colWidth * 2.0
    n.y = padding + i * rowHeight + rowHeight / 2
    n.fx = n.x
  })

  // Draw edges first (behind nodes)
  const linkGroup = g.append('g').attr('class', 'links')

  graphLinks.forEach(link => {
    const source = link.sourceNode
    const target = link.targetNode
    if (!source || !target) return

    const x1 = source.x + nodeWidth / 2
    const y1 = source.y
    const x2 = target.x - nodeWidth / 2
    const y2 = target.y

    linkGroup.append('path')
      .attr('d', `M${x1},${y1} C${(x1 + x2) / 2},${y1} ${(x1 + x2) / 2},${y2} ${x2},${y2}`)
      .attr('fill', 'none')
      .attr('stroke', getRelationColor(link.relationType))
      .attr('stroke-width', 1.5)
      .attr('stroke-opacity', 0.6)
      .attr('marker-end', `url(#arrow-${link.relationType || 'default'})`)

    const mx = (x1 + x2) / 2
    const my = (y1 + y2) / 2 - 8
    linkGroup.append('text')
      .attr('x', mx)
      .attr('y', my)
      .attr('text-anchor', 'middle')
      .attr('font-size', 10)
      .attr('fill', getRelationColor(link.relationType))
      .attr('opacity', 0.8)
      .text(link.sourceColumn ? `${link.sourceColumn} → ${link.targetColumn || '?'}` : '')
  })

  // Arrow markers
  const defs = svg.append('defs')
  const relationTypes = [...new Set(props.relations.map(r => r.relationType || 'default'))]
  relationTypes.forEach(type => {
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

  // Draw nodes
  const nodeGroup = g.append('g').attr('class', 'nodes')

  graphNodes.forEach(n => {
    const isSource = n.nodeType === 'source'
    const bgColor = isSource ? '#e3f2fd' : '#e8f5e9'
    const borderColor = isSource ? '#1565c0' : '#2e7d32'
    const textColor = isSource ? '#0d47a1' : '#1b5e20'

    const gNode = nodeGroup.append('g')
      .attr('transform', `translate(${n.x - nodeWidth / 2}, ${n.y - nodeHeight / 2})`)
      .style('cursor', 'pointer')

    const colText = n.columns.length ? `列: ${n.columns.join(', ')}` : '无列信息'
    gNode.append('title')
      .text(`${n.tableName}${n.alias ? ` (${n.alias})` : ''}\n类型: ${n.nodeType}\n${colText}`)

    gNode.append('rect')
      .attr('width', nodeWidth)
      .attr('height', nodeHeight)
      .attr('rx', 6)
      .attr('ry', 6)
      .attr('fill', bgColor)
      .attr('stroke', borderColor)
      .attr('stroke-width', 2)

    gNode.append('text')
      .attr('x', nodeWidth / 2)
      .attr('y', nodeHeight / 2)
      .attr('text-anchor', 'middle')
      .attr('dominant-baseline', 'middle')
      .attr('font-size', 13)
      .attr('font-weight', 600)
      .attr('fill', textColor)
      .text(n.tableName)

    if (n.alias && n.alias !== n.tableName) {
      gNode.append('text')
        .attr('x', nodeWidth / 2)
        .attr('y', nodeHeight + 14)
        .attr('text-anchor', 'middle')
        .attr('font-size', 10)
        .attr('fill', '#666')
        .text(`AS ${n.alias}`)
    }

    if (n.columns.length > 0) {
      const colG = nodeGroup.append('g')
        .attr('transform', `translate(${n.x - nodeWidth / 2}, ${n.y + nodeHeight / 2 + 4})`)

      n.columns.forEach((col, ci) => {
        colG.append('text')
          .attr('x', nodeWidth / 2)
          .attr('y', ci * 16 + 12)
          .attr('text-anchor', 'middle')
          .attr('font-size', 10)
          .attr('fill', '#888')
          .text(`📊 ${col}`)
      })
    }
  })
}

function getRelationColor(type) {
  const colors = {
    select: '#1565c0',
    join: '#e65100',
    where: '#6a1b9a',
    insert: '#2e7d32',
    update: '#c62828',
    delete: '#d84315',
    expression: '#00838f'
  }
  return colors[type] || '#78909c'
}

function setupResizeObserver() {
  if (!container.value || typeof ResizeObserver === 'undefined') return
  resizeObserver = new ResizeObserver(() => {
    nextTick(renderGraph)
  })
  resizeObserver.observe(container.value)
}

onMounted(() => {
  nextTick(() => {
    renderGraph()
    setupResizeObserver()
  })
})

onBeforeUnmount(() => {
  if (resizeObserver) {
    resizeObserver.disconnect()
    resizeObserver = null
  }
})

watch(() => [props.nodes, props.relations], () => nextTick(renderGraph), { deep: true })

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
}
.empty-hint {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
}
</style>
