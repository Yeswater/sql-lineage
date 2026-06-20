<template>
  <div ref="rootRef" class="vertical-split-pane">
    <div class="split-pane-top" :style="{ height: `${topPx}px` }">
      <slot name="top" />
    </div>
    <div
      class="split-pane-divider"
      role="separator"
      aria-orientation="horizontal"
      aria-label="拖动调整上下区域高度"
      @mousedown="startDrag"
    />
    <div class="split-pane-bottom" :style="{ height: `${bottomPx}px` }">
      <slot name="bottom" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'

/** 分隔条占用高度（px） */
const DIVIDER_HEIGHT = 6

const props = defineProps({
  /** 上半区默认占比（0~1） */
  defaultRatio: { type: Number, default: 0.5 },
  /** 上半区最小高度（px） */
  minTop: { type: Number, default: 120 },
  /** 下半区最小高度（px） */
  minBottom: { type: Number, default: 120 },
  /** 可选：localStorage 键，持久化比例 */
  storageKey: { type: String, default: '' }
})

const rootRef = ref(null)
const ratio = ref(clampRatio(props.defaultRatio))
const topPx = ref(0)
const bottomPx = ref(0)

let resizeObserver = null
let dragging = false

function clampRatio(value) {
  return Math.min(0.85, Math.max(0.15, value))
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
  const total = el.clientHeight
  if (total <= DIVIDER_HEIGHT) return

  const available = total - DIVIDER_HEIGHT
  let top = Math.round(available * ratio.value)
  top = Math.max(props.minTop, Math.min(available - props.minBottom, top))
  ratio.value = top / available
  topPx.value = top
  bottomPx.value = available - top
}

function startDrag(event) {
  dragging = true
  document.body.classList.add('vertical-split-pane--dragging')
  document.addEventListener('mousemove', onDrag)
  document.addEventListener('mouseup', stopDrag)
  event.preventDefault()
}

function onDrag(event) {
  if (!dragging || !rootRef.value) return
  const rect = rootRef.value.getBoundingClientRect()
  const available = rect.height - DIVIDER_HEIGHT
  let top = event.clientY - rect.top
  top = Math.max(props.minTop, Math.min(available - props.minBottom, top))
  ratio.value = top / available
  topPx.value = top
  bottomPx.value = available - top
  persistRatio()
}

function stopDrag() {
  if (!dragging) return
  dragging = false
  document.body.classList.remove('vertical-split-pane--dragging')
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
.vertical-split-pane {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  overflow: hidden;
}

.split-pane-top,
.split-pane-bottom {
  min-height: 0;
  overflow: hidden;
}

.split-pane-divider {
  flex-shrink: 0;
  height: 6px;
  cursor: row-resize;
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
  width: 36px;
  height: 3px;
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
.vertical-split-pane--dragging {
  cursor: row-resize !important;
  user-select: none !important;
}

.vertical-split-pane--dragging * {
  cursor: row-resize !important;
  user-select: none !important;
}
</style>
