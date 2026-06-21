<template>
  <div class="lineage-graph-g6" :class="{ 'graph-fill': fill, 'layout-column': layoutMode === 'column' }">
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
          placeholder="查找并定位节点"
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
      <template v-else-if="layoutMode === 'analysis'">
        <el-tag size="small" style="margin-right: 6px">源表</el-tag>
        <el-tag type="warning" size="small" style="margin-right: 6px">中心</el-tag>
        <el-tag type="success" size="small" style="margin-right: 6px">目标</el-tag>
        <el-tag v-if="showBaselineLegend" type="warning" size="small" effect="plain" style="margin-right: 6px">基线表</el-tag>
        <el-tag type="info" size="small" effect="plain" style="margin-right: 6px">未连线</el-tag>
      </template>
      <template v-else>
        <el-tag size="small" style="margin-right: 6px">源表</el-tag>
        <el-tag type="success" size="small" style="margin-right: 6px">目标表</el-tag>
        <el-tag v-if="showBaselineLegend" type="warning" size="small" style="margin-right: 6px">基线表</el-tag>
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
import { Graph, NodeEvent } from '@antv/g6'
import { ZoomIn, ZoomOut, FullScreen } from '@element-plus/icons-vue'
import { useAnalysisStore } from '../../stores/analysisStore'
import { graphZoomStepBySensitivity } from '../../shared/graphZoomSettings'
import {
  toG6AnalysisGraph,
  toG6BrowseTableGraph,
  toG6BrowseColumnGraph,
  toG6GlobalTableGraph,
  globalTableNodeLayoutSize,
  browseTableNodeId,
  resolveTableNodeLabel
} from '../../shared/lineageGraphAdapter'
import {
  browseDirectionLabel,
  filterBrowseTableEdges,
  filterBrowseTablesForGraph,
  filterColumnRelationsByDirection,
  pruneBrowseTableGraphByEdgeTypes,
  pruneColumnRelationsByEdgeTypes,
  pruneGlobalGraphByEdgeTypes,
  applyGlobalGraphDisplayFilters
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
  /** 边类型筛选（空数组表示全部，仅前端过滤） */
  edgeTypeFilter: { type: Array, default: () => [] },
  upstream: { type: Array, default: () => [] },
  downstream: { type: Array, default: () => [] },
  tableEdges: { type: Array, default: () => [] },
  columnRelations: { type: Array, default: () => [] },
  globalNodes: { type: Array, default: () => [] },
  globalEdges: { type: Array, default: () => [] },
  /** 全局图谱：是否展示无血缘边的孤立表 */
  showGlobalIsolatedNodes: { type: Boolean, default: false },
  /** 全局图谱：连通分量锚点表 */
  globalAnchorTable: { type: String, default: '' },
  height: { type: Number, default: 480 },
  /** 填满父容器高度 */
  fill: { type: Boolean, default: false },
  showLegend: { type: Boolean, default: true },
  /** 图例中是否展示基线表说明 */
  showBaselineLegend: { type: Boolean, default: false },
  /** 外部变更时递增以强制重建画布 */
  renderKey: { type: [Number, String], default: 0 }
})

const emit = defineEmits(['node-click'])

const analysisStore = useAnalysisStore()
const {
  lineageGraphWheelZoom,
  lineageGraphWheelSensitivity,
  lineageGraphShowEdgeType,
  lineageGraphNodeFullName
} = storeToRefs(analysisStore)

const zoomStep = computed(() => graphZoomStepBySensitivity(lineageGraphWheelSensitivity.value))
const confidenceLegend = confidenceLegendItems()
const viewBadge = computed(() => {
  if (props.layoutMode === 'global') return '全局表级血缘'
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
const lastSearchNodeId = ref('')
const nodeSearchOptions = ref([])
let graph = null
let resizeObserver = null
let resizeTimer = null

const isDotLayout = computed(() =>
  props.layoutMode === 'browse'
  || props.layoutMode === 'column'
  || props.layoutMode === 'global'
  || props.layoutMode === 'analysis'
)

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

function buildGraphDisplayOptions() {
  return {
    showEdgeType: lineageGraphShowEdgeType.value,
    nodeFullName: lineageGraphNodeFullName.value
  }
}

function buildGlobalGraphPayload(width, height, edgeFilter, display) {
  const edgeFiltered = pruneGlobalGraphByEdgeTypes(
    props.globalNodes,
    props.globalEdges,
    edgeFilter
  )
  const { nodes, edges } = applyGlobalGraphDisplayFilters(
    edgeFiltered.nodes,
    edgeFiltered.edges,
    {
      showIsolatedNodes: props.showGlobalIsolatedNodes,
      anchorTable: props.globalAnchorTable
    }
  )
  return toG6GlobalTableGraph(
    nodes,
    edges,
    props.globalAnchorTable || props.centerTable,
    width,
    height,
    display
  )
}

function buildGraphData(width, height) {
  const edgeFilter = props.edgeTypeFilter || []
  const hasEdgeFilter = edgeFilter.length > 0
  const display = buildGraphDisplayOptions()
  if (props.layoutMode === 'global') {
    return buildGlobalGraphPayload(width, height, edgeFilter, display)
  }
  if (props.layoutMode === 'browse') {
    const { upstream, downstream } = filterBrowseTablesForGraph(
      props.upstream,
      props.downstream,
      props.direction,
      props.maxDepth
    )
    const scopeInvolved = new Set([props.centerTable])
    upstream.forEach(item => item.tableName && scopeInvolved.add(String(item.tableName)))
    downstream.forEach(item => item.tableName && scopeInvolved.add(String(item.tableName)))
    const scopedEdges = filterBrowseTableEdges(props.tableEdges, scopeInvolved)
    const pruned = pruneBrowseTableGraphByEdgeTypes(
      props.centerTable,
      upstream,
      downstream,
      scopedEdges,
      edgeFilter
    )
    return toG6BrowseTableGraph(
      pruned.centerTable,
      pruned.upstream,
      pruned.downstream,
      pruned.tableEdges,
      width,
      height,
      { spokeWhenEmpty: !hasEdgeFilter, display }
    )
  }
  if (props.layoutMode === 'column') {
    const relations = pruneColumnRelationsByEdgeTypes(
      filterColumnRelationsByDirection(
        props.columnRelations,
        props.centerTable,
        props.centerColumn,
        props.direction
      ),
      edgeFilter
    )
    return toG6BrowseColumnGraph(
      relations,
      props.centerTable,
      props.centerColumn,
      width,
      height,
      display
    )
  }
  return toG6AnalysisGraph(
    props.nodes,
    props.relations,
    props.baselineNodes,
    display,
    width,
    height
  )
}

const hasData = computed(() => {
  const edgeFilter = props.edgeTypeFilter || []
  if (props.layoutMode === 'global') {
    const edgeFiltered = pruneGlobalGraphByEdgeTypes(
      props.globalNodes,
      props.globalEdges,
      edgeFilter
    )
    const { nodes, edges } = applyGlobalGraphDisplayFilters(
      edgeFiltered.nodes,
      edgeFiltered.edges,
      {
        showIsolatedNodes: props.showGlobalIsolatedNodes,
        anchorTable: props.globalAnchorTable
      }
    )
    return nodes.length > 0 && edges.length > 0
  }
  if (props.layoutMode === 'browse') {
    if (!props.centerTable) return false
    if (!edgeFilter.length) return true
    const { upstream, downstream } = filterBrowseTablesForGraph(
      props.upstream,
      props.downstream,
      props.direction,
      props.maxDepth
    )
    const scopeInvolved = new Set([props.centerTable])
    upstream.forEach(item => item.tableName && scopeInvolved.add(String(item.tableName)))
    downstream.forEach(item => item.tableName && scopeInvolved.add(String(item.tableName)))
    const scopedEdges = filterBrowseTableEdges(props.tableEdges, scopeInvolved)
    const pruned = pruneBrowseTableGraphByEdgeTypes(
      props.centerTable,
      upstream,
      downstream,
      scopedEdges,
      edgeFilter
    )
    return !!pruned.centerTable && pruned.tableEdges.length > 0
  }
  if (props.layoutMode === 'column') {
    const relations = pruneColumnRelationsByEdgeTypes(
      filterColumnRelationsByDirection(
        props.columnRelations,
        props.centerTable,
        props.centerColumn,
        props.direction
      ),
      edgeFilter
    )
    return !!props.centerTable && relations.length > 0
  }
  return (props.nodes?.length || 0) > 0 || (props.relations?.length || 0) > 0
})

function buildBehaviors() {
  const behaviors = [
    'drag-canvas',
    {
      type: 'zoom-canvas',
      key: 'zoom-canvas',
      enable: lineageGraphWheelZoom.value,
      sensitivity: lineageGraphWheelSensitivity.value
    }
  ]
  // 力导向/圆点模式禁止拖拽节点，避免布局持续抖动
  if (!isDotLayout.value) {
    behaviors.splice(1, 0, 'drag-element')
  }
  return behaviors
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

function buildGlobalLayoutOptions(width, height, nodeCount) {
  const spread = Math.max(140, Math.min(260, 90 + nodeCount * 3))
  return {
    type: 'force-atlas2',
    width,
    height,
    preventOverlap: true,
    nodeSize: (node) => {
      const size = node?.data?.layoutSize
      if (Array.isArray(size) && size.length >= 2) {
        return size
      }
      const tableName = node?.data?.tableName || node?.data?.label || ''
      return globalTableNodeLayoutSize(String(tableName))
    },
    nodeSpacing: 20,
    kr: Math.max(80, Math.min(220, 60 + nodeCount * 2)),
    kg: 0.08,
    ks: 0.035,
    ksmax: 5,
    mode: 'linlog',
    barnesHut: nodeCount > 80 ? true : undefined,
    prune: false,
    animation: false,
    maxIteration: Math.max(350, Math.min(800, 220 + nodeCount * 6)),
    minMovement: 0.35,
    linkDistance: spread
  }
}

function buildGraphOptions(data, width, height) {
  const usePreset = props.layoutMode === 'browse'
    || props.layoutMode === 'column'
    || props.layoutMode === 'analysis'
  const useForce = props.layoutMode === 'global'
  const useDotNode = usePreset || useForce
  const nodeCount = data?.nodes?.length || 0
  return {
    container: containerRef.value,
    width,
    height,
    devicePixelRatio: Math.max(2, window.devicePixelRatio || 1),
    autoFit: false,
    padding: 48,
    zoomRange: [0.15, 4],
    data,
    layout: useForce
      ? buildGlobalLayoutOptions(width, height, nodeCount)
      : usePreset
        ? { type: 'preset' }
        : { type: 'dagre', rankdir: 'LR', nodesep: 40, ranksep: 90 },
    node: {
      type: useDotNode ? 'circle' : 'rect',
      style: {
        port: false,
        labelPlacement: useDotNode ? 'right' : 'center',
        labelWordWrap: !useDotNode
      },
      state: {
        active: useDotNode
          ? { size: 8, lineWidth: 1 }
          : {
              stroke: '#fa8c16',
              lineWidth: 3,
              shadowBlur: 12,
              shadowColor: 'rgba(250,140,22,0.45)'
            },
        selected: useDotNode
          ? {
              size: 10,
              lineWidth: 2,
              fill: '#1677ff',
              stroke: '#0958d9',
              shadowBlur: 14,
              shadowColor: 'rgba(22, 119, 255, 0.55)',
              labelFill: '#1677ff',
              labelFontWeight: 700
            }
          : {
              stroke: '#1677ff',
              lineWidth: 3,
              shadowBlur: 10,
              shadowColor: 'rgba(22, 119, 255, 0.45)'
            }
      }
    },
    edge: {
      type: usePreset || useForce ? 'line' : 'polyline',
      style: {
        endArrow: true,
        lineWidth: 1.2,
        opacity: useForce ? 0.55 : 1
      }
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
  if (resizeTimer) {
    clearTimeout(resizeTimer)
    resizeTimer = null
  }
  graph?.destroy()
  graph = null
}

/** 从 G6 点击事件解析表名 */
function resolveTableNameFromClickEvent(event) {
  const targetId = event?.target?.id
  if (!targetId || !graph?.getNodeData) return ''
  try {
    const nodeData = graph.getNodeData(targetId)
    return nodeData?.data?.tableName || nodeData?.data?.label || ''
  } catch {
    return ''
  }
}

function bindGlobalLabelHover() {
  if (!graph || props.layoutMode !== 'global' || lineageGraphNodeFullName.value) return
  graph.off?.(NodeEvent.POINTER_ENTER)
  graph.off?.(NodeEvent.POINTER_LEAVE)
  graph.on(NodeEvent.POINTER_ENTER, (event) => {
    const targetId = event?.target?.id
    if (!targetId) return
    const nodeData = graph.getNodeData(targetId)
    const tableName = nodeData?.data?.tableName
    if (!tableName) return
    graph.updateNodeData([{
      id: targetId,
      style: {
        labelText: tableName,
        labelFontWeight: 600,
        labelMaxWidth: 220,
        size: 8
      }
    }])
    graph.draw?.()
  })
  graph.on(NodeEvent.POINTER_LEAVE, (event) => {
    const targetId = event?.target?.id
    if (!targetId || targetId === lastSearchNodeId.value) return
    const nodeData = graph.getNodeData(targetId)
    const tableName = nodeData?.data?.tableName || ''
    graph.updateNodeData([{
      id: targetId,
      style: {
        labelText: resolveTableNodeLabel(String(tableName), false),
        labelFontWeight: 400,
        labelMaxWidth: 160,
        size: 6
      }
    }])
    graph.draw?.()
  })
}

function defaultNodeLabel(tableName) {
  return resolveTableNodeLabel(String(tableName || ''), lineageGraphNodeFullName.value)
}

function bindNodeClickHandler() {
  if (!graph) return
  graph.off?.(NodeEvent.CLICK)
  graph.on(NodeEvent.CLICK, (event) => {
    const table = resolveTableNameFromClickEvent(event)
    if (table) emit('node-click', table)
  })
}

async function clearSearchHighlight() {
  if (!graph || !lastSearchNodeId.value) return
  const prevId = lastSearchNodeId.value
  try {
    await graph.setElementState(prevId, [], true)
    if (props.layoutMode === 'global') {
      const nodeData = graph.getNodeData(prevId)
      const tableName = nodeData?.data?.tableName || ''
      graph.updateNodeData([{ id: prevId, style: { labelText: defaultNodeLabel(tableName), labelFontWeight: 400 } }])
      graph.draw?.()
    }
  } catch {
    // ignore
  }
  lastSearchNodeId.value = ''
}

/** 搜索命中：高亮节点（圆点/矩形均支持 selected 状态） */
async function highlightSearchNode(nodeId) {
  if (!graph || !nodeId) return
  if (lastSearchNodeId.value && lastSearchNodeId.value !== nodeId) {
    await clearSearchHighlight()
  }
  const nodes = graph.getNodeData?.() || []
  const stateMap = {}
  nodes.forEach(n => {
    stateMap[n.id] = n.id === nodeId ? 'selected' : []
  })
  await graph.setElementState(stateMap, true)

  if (props.layoutMode === 'global' && !lineageGraphNodeFullName.value) {
    const nodeData = graph.getNodeData(nodeId)
    const tableName = nodeData?.data?.tableName
    if (tableName) {
      graph.updateNodeData([{
        id: nodeId,
        style: { labelText: tableName, labelFontWeight: 700, labelMaxWidth: 240 }
      }])
      graph.draw?.()
    }
  }
  lastSearchNodeId.value = nodeId
}

/** 将视口移动到节点并放大 */
async function focusAndZoomToNode(nodeId) {
  if (!graph || !nodeId) return
  const animation = { duration: 320, easing: 'ease-out' }
  await graph.focusElement(nodeId, animation)
  const { width, height } = getCanvasSize()
  const origin = [width / 2, height / 2]
  const currentZoom = graph.getZoom?.() || 1
  const targetZoom = Math.min(3.5, Math.max(1.85, currentZoom * 1.35))
  if (targetZoom > currentZoom * 1.02) {
    await graph.zoomTo(targetZoom, animation, origin)
  }
}

async function highlightNode(nodeId) {
  if (!graph || !nodeId) return
  await highlightSearchNode(nodeId)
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
  lastSearchNodeId.value = ''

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

    bindNodeClickHandler()
    bindGlobalLabelHover()

    if ((props.layoutMode === 'browse' || props.layoutMode === 'column') && data.centerNodeId && !isDotLayout.value) {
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
      if (resizeTimer) clearTimeout(resizeTimer)
      resizeTimer = setTimeout(async () => {
        if (!graph || !containerRef.value) return
        const size = getCanvasSize()
        if (size.width <= 320 && containerRef.value.clientWidth === 0) return
        graph.setSize(size.width, size.height)
        if (props.layoutMode === 'browse' || props.layoutMode === 'column') {
          const next = buildGraphData(size.width, size.height)
          syncNodeSearchOptions(next)
          graph.setData(next)
          bindNodeClickHandler()
          await graph.render()
          await graph.fitView({ padding: 48, animation: false })
        } else if (props.layoutMode !== 'global') {
          await graph.fitView({ padding: 48, animation: false })
        }
      }, 120)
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
  if (!graph) return
  if (!nodeId) {
    await clearSearchHighlight()
    return
  }
  try {
    await focusAndZoomToNode(nodeId)
    await highlightSearchNode(nodeId)
  } catch (error) {
    console.warn('定位节点失败', error)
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
    props.edgeTypeFilter,
    props.upstream,
    props.downstream,
    props.tableEdges,
    props.columnRelations,
    props.globalNodes,
    props.globalEdges,
    props.nodes,
    props.relations,
    props.height,
    props.fill,
    lineageGraphShowEdgeType.value,
    lineageGraphNodeFullName.value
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

async function exportGraph(options = {}) {
  const format = options.format || 'png'
  const filename = options.filename || `lineage-graph.${format === 'jpeg' ? 'jpg' : format}`
  if (!graph || !hasData.value) {
    throw new Error('暂无图谱数据')
  }
  await graph.fitView({ padding: 48, animation: false })

  if (format === 'svg') {
    await exportGraphAsSvg(filename)
    return
  }

  const mimeType = format === 'jpeg' ? 'image/jpeg' : 'image/png'
  const dataUrl = await graph.toDataURL({
    mode: 'overall',
    type: mimeType,
    encoderOptions: format === 'jpeg' ? 0.92 : undefined
  })
  downloadDataUrl(dataUrl, filename)
}

/** 导出 SVG：优先序列化 DOM 中的 SVG；Canvas 渲染器下嵌入高清 PNG */
async function exportGraphAsSvg(filename) {
  const container = containerRef.value
  const nativeSvg = container?.querySelector('svg')
  if (nativeSvg) {
    const svgStr = new XMLSerializer().serializeToString(nativeSvg)
    const blob = new Blob([svgStr], { type: 'image/svg+xml;charset=utf-8' })
    saveBlob(blob, filename)
    return
  }
  const pngUrl = await graph.toDataURL({ mode: 'overall', type: 'image/png' })
  const { width, height } = getCanvasSize()
  const svgDoc = [
    '<?xml version="1.0" encoding="UTF-8"?>',
    `<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}">`,
    `<image xlink:href="${pngUrl}" width="${width}" height="${height}"/>`,
    '</svg>'
  ].join('\n')
  saveBlob(new Blob([svgDoc], { type: 'image/svg+xml;charset=utf-8' }), filename)
}

function downloadDataUrl(dataUrl, filename) {
  const anchor = document.createElement('a')
  anchor.href = dataUrl
  anchor.download = filename
  anchor.click()
}

function saveBlob(blob, filename) {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}

async function exportSvg(filename = 'lineage-graph.svg') {
  await exportGraph({ format: 'svg', filename })
}

async function exportAsImageBlob() {
  if (!graph || !hasData.value) return null
  await graph.fitView({ padding: 48, animation: false })
  const dataUrl = await graph.toDataURL({ mode: 'overall', type: 'image/png' })
  const res = await fetch(dataUrl)
  return res.blob()
}

/** 自动布局：将图谱缩放至可视区域 */
async function fitGraph() {
  if (!graph) return
  await graph.fitView({ padding: 48, animation: { duration: 220 } })
}

defineExpose({ exportGraph, exportSvg, exportAsImageBlob, renderGraph, fitGraph })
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

.lineage-graph-g6.layout-column .graph-container {
  padding-top: 52px;
}

.lineage-graph-g6.layout-column .confidence-legend {
  margin-top: 4px;
  padding: 4px 0;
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
