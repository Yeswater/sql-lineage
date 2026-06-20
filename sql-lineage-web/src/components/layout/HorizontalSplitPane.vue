<template>
  <div ref="rootRef" class="horizontal-split-pane">
    <div class="split-pane-left" :style="{ width: `${leftPx}px` }">
      <slot name="left" />
    </div>
    <div
      class="split-pane-divider"
      role="separator"
      aria-orientation="vertical"
      aria-label="拖动调整左右区域宽度"
      @mousedown="startDrag"
    />
    <div class="split-pane-right" :style="{ width: `${rightPx}px` }">
      <slot name="right" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'

/** 分隔条占用宽度（px） */
const DIVIDER_WIDTH = 6

const props = defineProps({
  /** 左侧默认占比（0~1） */
  defaultRatio: { type: Number, default: 0.38 },
  /** 左侧最小宽度（px） */
  minLeft: { type: Number, default: 280 },
  /** 右侧最小宽度（px） */
  minRight: { type: Number, default: 400 },
  /** 可选：localStorage 键，持久化比例 */
  storageKey: { type: String, default: '' }
})

const rootRef = ref(null)
const ratio = ref(clampRatio(props.defaultRatio))
const leftPx = ref(0)
const rightPx = ref(0)

let resizeObserver = null
let dragging = false

function clampRatio(value) {
  return Math.min(0.75, Math.max(0.22, value))
}

function loadStoredRatio() {
  if (!props.storageKey) return
  const saved = localStorage.getItem(props.storageKey)
  if (saved == null) return
  const parsed = Number.parseFloat(saved)
  if (Number.isFinite(parsed)) {
    ratio.value = clampRatio(parsed)
  }
}

function persistRatio() {
  if (!props.storageKey) return
  localStorage.setItem(props.storageKey, String(ratio.value))
}

function measure() {
  const el = rootRef.value
  if (!el) return
  const total = el.clientWidth
  if (total <= DIVIDER_WIDTH) return

  const available = total - DIVIDER_WIDTH
  let left = Math.round(available * ratio.value)
  left = Math.max(props.minLeft, Math.min(available - props.minRight, left))
  ratio.value = left / available
  leftPx.value = left
  rightPx.value = available - left
}

function startDrag(event) {
  dragging = true
  document.body.classList.add('horizontal-split-pane--dragging')
  document.addEventListener('mousemove', onDrag)
  document.addEventListener('mouseup', stopDrag)
  event.preventDefault()
}

function onDrag(event) {
  if (!dragging || !rootRef.value) return
  const rect = rootRef.value.getBoundingClientRect()
  const available = rect.width - DIVIDER_WIDTH
  let left = event.clientX - rect.left
  left = Math.max(props.minLeft, Math.min(available - props.minRight, left))
  ratio.value = left / available
  leftPx.value = left
  rightPx.value = available - left
  persistRatio()
}

function stopDrag() {
  if (!dragging) return
  dragging = false
  document.body.classList.remove('horizontal-split-pane--dragging')
  document.removeEventListener('mousemove', onDrag)
  document.removeEventListener('mouseup', stopDrag)
}

onMounted(() => {
  loadStoredRatio()
  measure()
  resizeObserver = new ResizeObserver(measure)
  if (rootRef.value) {
    resizeObserver.observe(rootRef.value)
  }
})

onBeforeUnmount(() => {
  stopDrag()
  resizeObserver?.disconnect()
})
</script>

<style scoped>
.horizontal-split-pane {
  display: flex;
  flex-direction: row;
  width: 100%;
  height: 100%;
  min-height: 0;
  overflow: hidden;
}

.split-pane-left,
.split-pane-right {
  min-width: 0;
  min-height: 0;
  overflow: hidden;
}

.split-pane-divider {
  flex-shrink: 0;
  width: 6px;
  cursor: col-resize;
  background: var(--el-border-color-lighter);
  position: relative;
  touch-action: none;
}

.split-pane-divider::after {
  content: '';
  position: absolute;
  left: 50%;
  top: 50%;
  transform: translate(-50%, -50%);
  width: 3px;
  height: 36px;
  border-radius: 2px;
  background: var(--el-border-color);
}

.split-pane-divider:hover {
  background: var(--el-color-primary-light-8);
}

.split-pane-divider:hover::after {
  background: var(--el-color-primary);
}
</style>

<style>
.horizontal-split-pane--dragging {
  cursor: col-resize !important;
  user-select: none !important;
}

.horizontal-split-pane--dragging * {
  cursor: col-resize !important;
  user-select: none !important;
}
</style>
