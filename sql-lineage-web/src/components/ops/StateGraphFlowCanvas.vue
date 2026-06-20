<template>
  <VueFlow
    :nodes="flowNodes"
    :edges="flowEdges"
    :node-types="nodeTypes"
    :nodes-draggable="false"
    :nodes-connectable="false"
    :elements-selectable="true"
    :pan-on-drag="[1, 2]"
    :zoom-on-scroll="true"
    :min-zoom="0.35"
    :max-zoom="1.2"
    :fit-view-on-init="true"
    class="state-graph-flow"
    @node-click="onNodeClick"
    @pane-click="onPaneClick"
    @nodes-initialized="onNodesInitialized"
  />
</template>

<script setup>
import { computed, markRaw, watch, nextTick } from 'vue'
import { VueFlow, useVueFlow, MarkerType } from '@vue-flow/core'
import '@vue-flow/core/dist/style.css'
import '@vue-flow/core/dist/theme-default.css'
import StateGraphFlowNode from './StateGraphFlowNode.vue'

const props = defineProps({
  nodes: { type: Array, default: () => [] },
  edges: { type: Array, default: () => [] },
  selectedNodeName: { type: String, default: '' }
})

const emit = defineEmits(['node-select'])

const nodeTypes = { stateGraph: markRaw(StateGraphFlowNode) }

const { fitView } = useVueFlow()

const flowNodes = computed(() =>
  props.nodes.map((n) => ({
    ...n,
    selected: n.id === props.selectedNodeName
  }))
)

const flowEdges = computed(() =>
  props.edges.map((e) => ({
    ...e,
    markerEnd: {
      type: MarkerType.ArrowClosed,
      color: e.data?.onActivePath ? '#606266' : '#c0c4cc',
      width: 16,
      height: 16
    }
  }))
)

function onNodeClick({ node }) {
  emit('node-select', node.data)
}

function onPaneClick() {
  emit('node-select', null)
}

function onNodesInitialized() {
  fitView({ padding: 0.12, duration: 150 })
}

watch(
  () => [props.nodes, props.edges],
  async () => {
    await nextTick()
    onNodesInitialized()
  },
  { deep: true }
)
</script>

<style scoped>
.state-graph-flow {
  width: 100%;
  height: 100%;
  background: linear-gradient(180deg, var(--el-fill-color-blank) 0%, var(--el-fill-color-light) 100%);
}
.state-graph-flow :deep(.vue-flow__edge-text) {
  font-size: 10px;
  fill: #909399;
}
.state-graph-flow :deep(.vue-flow__pane) {
  cursor: grab;
}
.state-graph-flow :deep(.vue-flow__handle) {
  opacity: 0;
  width: 1px;
  height: 1px;
  min-width: 0;
  min-height: 0;
  border: none;
  background: transparent;
  pointer-events: none;
}
</style>
