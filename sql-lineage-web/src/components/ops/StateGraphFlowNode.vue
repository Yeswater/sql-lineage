<template>
  <div
    class="sg-node"
    :class="[
      statusClass,
      { 'sg-node--inactive': !data.onActivePath, 'sg-node--selected': selected }
    ]"
  >
    <Handle id="left" type="target" :position="Position.Left" class="sg-handle" />
    <Handle id="right" type="source" :position="Position.Right" class="sg-handle" />
    <Handle id="top-in" type="target" :position="Position.Top" class="sg-handle" />
    <Handle id="top-out" type="source" :position="Position.Top" class="sg-handle" />
    <Handle id="bottom-in" type="target" :position="Position.Bottom" class="sg-handle" />
    <Handle id="bottom-out" type="source" :position="Position.Bottom" class="sg-handle" />

    <div class="sg-node__title">{{ data.label }}</div>
    <div class="sg-node__status">{{ statusLabel }}</div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { Handle, Position } from '@vue-flow/core'

const props = defineProps({
  id: { type: String, required: true },
  data: { type: Object, required: true },
  selected: { type: Boolean, default: false }
})

const STATUS_LABEL = {
  COMPLETED: '完成',
  RUNNING: '运行中',
  FAILED: '失败',
  SKIPPED: '跳过',
  PENDING: '待执行'
}

const statusLabel = computed(() => STATUS_LABEL[props.data.nodeStatus] || props.data.nodeStatus || '待执行')

const statusClass = computed(() => {
  const s = (props.data.nodeStatus || 'PENDING').toLowerCase()
  return `sg-node--${s}`
})
</script>

<style scoped>
.sg-node {
  width: 88px;
  min-height: 48px;
  padding: 6px 8px;
  border-radius: 6px;
  border: 1.5px solid #c0c4cc;
  background: #f4f4f5;
  box-sizing: border-box;
  text-align: center;
  cursor: pointer;
  transition: box-shadow 0.15s ease, opacity 0.15s ease;
}
.sg-node:hover {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
}
.sg-node--selected {
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.45);
}
.sg-node--inactive {
  opacity: 0.48;
}
.sg-node--completed {
  background: #f0f9eb;
  border-color: #67c23a;
}
.sg-node--running {
  background: #ecf5ff;
  border-color: #409eff;
}
.sg-node--failed {
  background: #fef0f0;
  border-color: #f56c6c;
}
.sg-node--skipped {
  background: #fdf6ec;
  border-color: #e6a23c;
}
.sg-node--pending {
  background: #f4f4f5;
  border-color: #c0c4cc;
}
.sg-node__title {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-primary, #303133);
  line-height: 1.3;
}
.sg-node__status {
  margin-top: 2px;
  font-size: 10px;
  color: #909399;
}
.sg-node--completed .sg-node__status { color: #67c23a; }
.sg-node--failed .sg-node__status { color: #f56c6c; }
.sg-handle {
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
