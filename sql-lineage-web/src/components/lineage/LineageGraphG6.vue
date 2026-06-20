<template>
  <div class="lineage-graph-g6" :class="{ 'graph-fill': fill }">
    <div v-if="!hasData" class="empty-hint">
      <el-empty description="暂无血缘数据" />
    </div>
    <div v-show="hasData" class="graph-shell">
      <div class="graph-toolbar">
        <el-button-group>
          <el-button size="small" :icon="ZoomIn" title="放大" @click="handleZoomIn" />
          <el-button size="small" :icon="ZoomOut" title="缩小" @click="handleZoomOut" />
          <el-button size="small" :icon="FullScreen" title="适应画布" @click="handleFitView" />
        </el-button-group>
        <el-select
          v-model="searchNodeId"
          class="node-search"
          filterable
          clearable
          size="small"
          placeholder="查找节点"
          @change="handleFindNode"
        >
          <el-option
            v-for="item in nodeSearchOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
        <el-button
          v-if="focusCenterNodeId"
          size="small"
          type="warning"
          plain
          @click="handleFocusCenter"
        >
          定位当前
        </el-button>
        <span v-if="viewBadge" class="view-badge">{{ viewBadge }}</span>
      </div>
      <div
        ref="containerRef"
        class="graph-container"
        :style="containerStyle"
      />
    </div>
    <div v-if="hasData && showLegend" class="confidence-legend">
      <span class="legend-title">图例：</span>
      <el-tag v-if="layoutMode === 'browse'" size="small" style="margin-right: 6px">上游</el-tag>
      <el-tag v-if="layoutMode === 'browse'" type="warning" size="small" style="margin-right: 6px">当前表</el-tag>
      <el-tag v-if="layoutMode === 'browse'" type="success" size="small" style="margin-right: 6px">下游</el-tag>
      <template v-else-if="layoutMode === 'column'">
        <el-tag size="small" style="margin-right: 6px">上游</el-tag>
        <el-tag type="warning" size="small" style="margin-right: 6px">当前表/列</el-tag>
        <el-tag type="success" size="small" style="margin-right: 6px">下游</el-tag>
      </template>
      <template v-else>
        <el-tag size="small" style="margin-right: 6px">源表</el-tag>
        <el-tag type="success" size="small" style="margin-right: 6px">目标表</el-tag>
      </template>
      <span class="legend-divider">|</span>
      <span class="legend-subtitle">边颜色=置信度</span>
      <el-tag
        v-for="c in confidenceLegend"
        :key="c.key"
        size="small"
        :style="{ backgroundColor: c.color, color: '#fff', border: 'none' }"
      >
        {{ c.label }}
      </el-tag>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { storeToRefs } from 'pinia'
import { Graph } from '@antv/g6'
import { ZoomIn, ZoomOut, FullScreen } from '@element-plus/icons-vue'
import { useAnalysisStore } from '../../stores/analysisStore'
import { graphZoomStepBySensitivity } from '../../shared/graphZoomSettings'
import {
  toG6AnalysisGraph,
  toG6BrowseTableGraph,
  toG6BrowseColumnGraph,
  browseTableNodeId
} from '../../shared/lineageGraphAdapter'
import {
  browseDirectionLabel,
  filterBrowseTableEdges,
  filterBrowseTablesForGraph,
  filterColumnRelationsByDirection
} from '../../shared/browseLineageFilters'
import { confidenceLegendItems } from '../../shared/utils'

const props = defineProps({
  layoutMode: { type: String, default: 'analysis' },
  nodes: { type: Array, default: () => [] },
  relations: { type: Array, default: () => [] },
  baselineNodes: { type: Array, default: () => [] },
  centerTable: { type: String, default: '' },
  centerColumn: { type: String, default: '' },
  /** 视图模式：both | upstream | downstream */
  direction: { type: String, default: 'both' },
  /** 展示深度 */
  maxDepth: { type: Number, default: 10 },
  upstream: { type: Array, default: () => [] },
  downstream: { type: Array, default: () => [] },
  tableEdges: { type: Array, default: () => [] },
  columnRelations: { type: Array, default: () => [] },
  height: { type: Number, default: 480 },
  /** 填满父容器高度 */
  fill: { type: Boolean, default: false },
  showLegend: { type: Boolean, default: true },
  /** 外部变更时递增以强制重建画布 */
  renderKey: { type: [Number, String], default: 0 }
})

const analysisStore = useAnalysisStore()
const { lineageGraphWheelZoom, lineageGraphWheelSensitivity } = storeToRefs(analysisStore)

const zoomStep = computed(() => graphZoomStepBySensitivity(lineageGraphWheelSensitivity.value))
const confidenceLegend = confidenceLegendItems()
const viewBadge = computed(() => {
  if (props.layoutMode !== 'browse' && props.layoutMode !== 'column') return ''
  return `${browseDirectionLabel(props.direction)} · 深度 ${props.maxDepth}`
})

const centerNodeId = ref('')

/** 定位当前按钮用的中心节点 ID（渲染前也可从 props 推导） */
const focusCenterNodeId = computed(() => {
  if (centerNodeId.value) return centerNodeId.value
  if ((props.layoutMode === 'browse' || props.layoutMode === 'column') && props.centerTable) {
    return browseTableNodeId(props.centerTable)
  }
  return ''
})
const containerRef = ref(null)
const searchNodeId = ref('')
const nodeSearchOptions = ref([])
let graph = null
let resizeObserver = null

const containerStyle = computed(() => {
  if (props.fill) {
    return { height: '100%', minHeight: '420px' }
  }
  return { height: `${props.height}px` }
})

function getCanvasSize() {
  const el = containerRef.value
  const width = el?.clientWidth || 960
  const height = props.fill
    ? (el?.clientHeight || 520)
    : props.height
  return { width: Math.max(width, 320), height: Math.max(height, 360) }
}

function buildGraphData(width, height) {
  if (props.layoutMode === 'browse') {
    const { upstream, downstream } = filterBrowseTablesForGraph(
      props.upstream,
      props.downstream,
      props.direction,
      props.maxDepth
    )
    const involved = new Set([props.centerTable])
    upstream.forEach(item => item.tableName && involved.add(String(item.tableName)))
    downstream.forEach(item => item.tableName && involved.add(String(item.tableName)))
    const tableEdges = filterBrowseTableEdges(props.tableEdges, involved)
    return toG6BrowseTableGraph(
      props.centerTable,
      upstream,
      downstream,
      tableEdges,
      width,
      height
    )
  }
  if (props.layoutMode === 'column') {
    const relations = filterColumnRelationsByDirection(
      props.columnRelations,
      props.centerTable,
      props.centerColumn,
      props.direction
    )
    return toG6BrowseColumnGraph(
      relations,
      props.centerTable,
      props.centerColumn,
      width,
      height
    )
  }
  return toG6AnalysisGraph(props.nodes, props.relations, props.baselineNodes)
}

const hasData = computed(() => {
  if (props.layoutMode === 'browse') return !!props.centerTable
  if (props.layoutMode === 'column') {
    return !!props.centerTable
      && filterColumnRelationsByDirection(
        props.columnRelations,
        props.centerTable,
        props.centerColumn,
        props.direction
      ).length > 0
  }
  return (props.nodes?.length || 0) > 0 || (props.relations?.length || 0) > 0
})

function buildBehaviors() {
  return [
    'drag-canvas',
    'drag-element',
    {
      type: 'zoom-canvas',
      key: 'zoom-canvas',
      enable: lineageGraphWheelZoom.value,
      sensitivity: lineageGraphWheelSensitivity.value
    }
  ]
}

function applyWheelZoomSettings() {
  if (!graph) return
  try {
    graph.updateBehavior({
      key: 'zoom-canvas',
      enable: lineageGraphWheelZoom.value,
      sensitivity: lineageGraphWheelSensitivity.value
    })
  } catch {
    // 行为尚未注册时忽略，renderGraph 会重新挂载
  }
}

function buildGraphOptions(data, width, height) {
  const usePreset = props.layoutMode === 'browse' || props.layoutMode === 'column'
  return {
    container: containerRef.value,
    width,
    height,
    autoFit: false,
    padding: 32,
    zoomRange: [0.15, 4],
    data,
    layout: usePreset
      ? { type: 'preset' }
      : { type: 'dagre', rankdir: 'LR', nodesep: 40, ranksep: 90 },
    node: {
      type: 'rect',
      style: {
        port: false,
        labelPlacement: 'center',
        labelWordWrap: true
      },
      state: {
        active: {
          stroke: '#fa8c16',
          lineWidth: 3,
          shadowBlur: 12,
          shadowColor: 'rgba(250,140,22,0.45)'
        }
      }
    },
    edge: {
      type: usePreset ? 'line' : 'polyline',
      style: { endArrow: true, lineWidth: 1.2 }
    },
    behaviors: buildBehaviors()
  }
}

function syncNodeSearchOptions(data) {
  nodeSearchOptions.value = (data.nodes || []).map(node => {
    const tableName = node.data?.tableName || node.data?.label || node.id
    const role = node.data?.nodeType
    const roleText = role === 'center' ? '（当前）' : role === 'upstream' ? '（上游）' : role === 'downstream' ? '（下游）' : ''
    return {
      value: node.id,
      label: `${tableName}${roleText}`
    }
  })
  centerNodeId.value = data.centerNodeId || ''
}

function destroyGraph() {
  resizeObserver?.disconnect()
  resizeObserver = null
  graph?.destroy()
  graph = null
}

async function highlightNode(nodeId) {
  if (!graph || !nodeId) return
  try {
    if (!graph.setElementState) return
    const nodes = graph.getNodeData?.() || []
    nodes.forEach(n => {
      graph.setElementState(n.id, 'active', n.id === nodeId)
    })
  } catch {
    // ignore state API differences
  }
}

async function focusCenterNode(nodeId) {
  if (!nodeId) return
  await highlightNode(nodeId)
}

async function renderGraph() {
  if (!containerRef.value || !hasData.value) return

  await nextTick()
  await new Promise(resolve => requestAnimationFrame(resolve))

  // Tab 未激活时容器宽高可能为 0，短暂等待布局完成
  if (containerRef.value.clientWidth === 0) {
    await new Promise(resolve => setTimeout(resolve, 80))
  }

  const { width, height } = getCanvasSize()
  let data
  try {
    data = buildGraphData(width, height)
  } catch (error) {
    console.error('血缘图谱数据构建失败', error)
    nodeSearchOptions.value = []
    centerNodeId.value = ''
    return
  }

  destroyGraph()
  searchNodeId.value = ''

  if (!data.nodes.length) {
    nodeSearchOptions.value = []
    centerNodeId.value = ''
    return
  }

  syncNodeSearchOptions(data)

  try {
    graph = new Graph(buildGraphOptions(data, width, height))
    await graph.render()
    await graph.fitView({ padding: 48, animation: false })

    if ((props.layoutMode === 'browse' || props.layoutMode === 'column') && data.centerNodeId) {
      await focusCenterNode(data.centerNodeId)
    }
  } catch (error) {
    console.error('血缘图谱渲染失败', error)
    destroyGraph()
    return
  }

  if (containerRef.value) {
    resizeObserver = new ResizeObserver(() => {
      if (!graph || !containerRef.value) return
      const size = getCanvasSize()
      if (size.width <= 320 && containerRef.value.clientWidth === 0) return
      graph.setSize(size.width, size.height)
      if (props.layoutMode === 'browse' || props.layoutMode === 'column') {
        const next = buildGraphData(size.width, size.height)
        syncNodeSearchOptions(next)
        graph.setData(next)
        graph.render().then(async () => {
          await graph.fitView({ padding: 48, animation: false })
          if (next.centerNodeId) await focusCenterNode(next.centerNodeId)
        }).catch(err => console.error('血缘图谱缩放刷新失败', err))
      } else {
        graph.fitView({ padding: 48, animation: false })
      }
    })
    resizeObserver.observe(containerRef.value)
  }
}

function getZoomOrigin() {
  const { width, height } = getCanvasSize()
  return [width / 2, height / 2]
}

async function handleZoomIn() {
  if (!graph) return
  await graph.zoomBy(zoomStep.value, { duration: 180 }, getZoomOrigin())
}

async function handleZoomOut() {
  if (!graph) return
  await graph.zoomBy(1 / zoomStep.value, { duration: 180 }, getZoomOrigin())
}

async function handleFitView() {
  if (!graph) return
  await graph.fitView({ padding: 48, animation: { duration: 220 } })
  if (focusCenterNodeId.value) await highlightNode(focusCenterNodeId.value)
}

async function handleFindNode(nodeId) {
  if (!graph || !nodeId) return
  try {
    await graph.focusElement(nodeId, { duration: 280 })
    await highlightNode(nodeId)
  } catch {
    await handleFitView()
  }
}

async function handleFocusCenter() {
  const nodeId = focusCenterNodeId.value
  if (!graph || !nodeId) return
  searchNodeId.value = nodeId
  await handleFindNode(nodeId)
}

watch(
  () => [
    props.renderKey,
    props.layoutMode,
    props.centerTable,
    props.centerColumn,
    props.direction,
    props.maxDepth,
    props.upstream,
    props.downstream,
    props.tableEdges,
    props.columnRelations,
    props.nodes,
    props.relations,
    props.height,
    props.fill
  ],
  () => { nextTick(() => renderGraph()) },
  { deep: true }
)

watch(
  [lineageGraphWheelZoom, lineageGraphWheelSensitivity],
  () => { applyWheelZoomSettings() }
)

onMounted(() => {
  nextTick(() => renderGraph())
})

onBeforeUnmount(() => {
  destroyGraph()
})

async function exportSvg(filename = 'lineage-graph.svg') {
  if (!graph || !hasData.value) return
  const dataUrl = await graph.toDataURL({ mode: 'overall', type: 'image/png' })
  const a = document.createElement('a')
  a.href = dataUrl
  a.download = filename.replace(/\.svg$/, '.png')
  a.click()
}

async function exportAsImageBlob() {
  if (!graph || !hasData.value) return null
  const dataUrl = await graph.toDataURL({ mode: 'overall', type: 'image/png' })
  const res = await fetch(dataUrl)
  return res.blob()
}

defineExpose({ exportSvg, exportAsImageBlob, renderGraph })
</script>

<style scoped>
.lineage-graph-g6 {
  width: 100%;
}

.lineage-graph-g6.graph-fill {
  height: 100%;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.lineage-graph-g6.graph-fill .graph-shell {
  flex: 1;
  min-height: 420px;
}

.graph-shell {
  position: relative;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.graph-toolbar {
  position: absolute;
  top: 10px;
  right: 10px;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  backdrop-filter: blur(4px);
}

.node-search {
  width: 200px;
}

.lineage-graph-g6.graph-fill .graph-container {
  flex: 1;
  min-height: 420px;
}

.graph-container {
  width: 100%;
  flex: 1;
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 6px;
  background: var(--el-bg-color, #fff);
}

.empty-hint {
  padding: 24px 0;
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.confidence-legend {
  margin-top: 8px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}

.view-badge {
  font-size: 11px;
  color: var(--el-text-color-secondary, #909399);
  white-space: nowrap;
  padding: 0 4px;
}

.legend-title {
  font-size: 11px;
  color: #909399;
  margin-right: 4px;
}

.legend-divider {
  margin: 0 8px;
  color: var(--el-border-color, #dcdfe6);
  font-size: 11px;
}

.legend-subtitle {
  font-size: 11px;
  color: #909399;
  margin-right: 6px;
}
</style>
