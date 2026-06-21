<template>
  <el-drawer
    :model-value="modelValue"
    :title="title"
    :direction="direction"
    :size="drawerSize"
    :destroy-on-close="destroyOnClose"
    :append-to-body="appendToBody"
    class="context-drawer"
    :class="{ 'context-drawer--resizable': resizable }"
    @update:model-value="emit('update:modelValue', $event)"
    @close="emit('close')"
  >
    <div
      v-if="resizable && direction === 'rtl'"
      class="context-drawer__resize-handle"
      role="separator"
      aria-orientation="vertical"
      aria-label="拖动调整抽屉宽度"
      @mousedown="startResize"
    />
    <div class="context-drawer__body">
      <slot />
    </div>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  /** 抽屉是否可见（v-model） */
  modelValue: { type: Boolean, default: false },
  /** 抽屉标题 */
  title: { type: String, default: '' },
  /** 弹出方向 */
  direction: { type: String, default: 'rtl' },
  /** 抽屉宽度 */
  size: { type: String, default: '400px' },
  /** 关闭时销毁内容 */
  destroyOnClose: { type: Boolean, default: true },
  /** 挂载到 body */
  appendToBody: { type: Boolean, default: true },
  /** 是否允许拖动调整宽度 */
  resizable: { type: Boolean, default: true },
  /** 宽度持久化 localStorage 键 */
  storageKey: { type: String, default: '' },
  /** 最小宽度 px */
  minWidth: { type: Number, default: 320 },
  /** 最大宽度占视口比例 */
  maxWidthRatio: { type: Number, default: 0.92 }
})

const emit = defineEmits(['update:modelValue', 'close'])

const drawerWidth = ref(parseSize(props.size))

/** 解析 size 字符串为像素 */
function parseSize(size) {
  if (typeof size === 'number') {
    return size
  }
  const raw = String(size || '400px').trim()
  const minMatch = raw.match(/^min\(([\d.]+)vw,\s*(\d+)px\)$/i)
  if (minMatch) {
    const vw = (window.innerWidth * Number.parseFloat(minMatch[1])) / 100
    return Math.min(vw, Number.parseInt(minMatch[2], 10))
  }
  const px = Number.parseInt(raw, 10)
  return Number.isFinite(px) ? px : 400
}

function loadStoredWidth() {
  if (!props.storageKey) {
    return
  }
  const saved = localStorage.getItem(props.storageKey)
  if (saved == null) {
    return
  }
  const parsed = Number.parseInt(saved, 10)
  if (Number.isFinite(parsed)) {
    drawerWidth.value = parsed
  }
}

function persistWidth() {
  if (!props.storageKey) {
    return
  }
  localStorage.setItem(props.storageKey, String(drawerWidth.value))
}

function clampWidth(value) {
  const max = Math.round(window.innerWidth * props.maxWidthRatio)
  return Math.max(props.minWidth, Math.min(max, value))
}

watch(
  () => props.size,
  (val) => {
    if (!props.storageKey) {
      drawerWidth.value = parseSize(val)
    }
  }
)

loadStoredWidth()

const drawerSize = computed(() => `${clampWidth(drawerWidth.value)}px`)

let resizing = false

function startResize(event) {
  if (!props.resizable) {
    return
  }
  resizing = true
  const startX = event.clientX
  const startWidth = drawerWidth.value
  document.body.classList.add('context-drawer--dragging')

  function onMove(e) {
    if (!resizing) {
      return
    }
    const delta = startX - e.clientX
    drawerWidth.value = clampWidth(startWidth + delta)
  }

  function onUp() {
    resizing = false
    document.body.classList.remove('context-drawer--dragging')
    document.removeEventListener('mousemove', onMove)
    document.removeEventListener('mouseup', onUp)
    persistWidth()
  }

  document.addEventListener('mousemove', onMove)
  document.addEventListener('mouseup', onUp)
}
</script>

<style scoped>
.context-drawer__body {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.context-drawer__resize-handle {
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 6px;
  cursor: col-resize;
  z-index: 2;
  touch-action: none;
}

.context-drawer__resize-handle:hover {
  background: rgba(64, 158, 255, 0.15);
}

:global(.context-drawer .el-drawer__body) {
  position: relative;
  padding: 12px 16px 16px;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

:global(.context-drawer--dragging) {
  cursor: col-resize;
  user-select: none;
}

@media (prefers-reduced-motion: reduce) {
  .context-drawer__resize-handle:hover {
    background: transparent;
  }
}
</style>
