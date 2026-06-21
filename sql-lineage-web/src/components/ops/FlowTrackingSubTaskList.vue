<template>
  <div v-loading="loading" class="sub-task-list">
    <div v-if="!batchTaskId" class="sub-task-list__placeholder">
      选择上方批次任务查看 SQL 子任务
    </div>
    <div v-else-if="!items.length && !loading" class="sub-task-list__placeholder">
      暂无子任务，请确认该任务已执行过 SQL 分析
    </div>
    <div v-else class="sub-task-list__rows">
      <div class="sub-task-row sub-task-row--header">
        <span class="col-index">#</span>
        <span class="col-sql">SQL</span>
        <span class="col-status">状态</span>
        <span class="col-error">失败原因</span>
        <span class="col-confidence">置信度</span>
        <span class="col-nodes">节点</span>
      </div>
      <div
        v-for="sub in items"
        :key="sub.subTaskId || sub.sqlIndex"
        class="sub-task-row"
        :class="{ active: selectedSubTaskId === sub.subTaskId }"
        @click="emit('select', sub)"
      >
        <span class="col-index">{{ sub.sqlIndex ?? '-' }}</span>
        <div class="col-sql">
          <SqlPreviewCell v-if="sub.sqlPreview" :sql="sub.sqlPreview" :max-len="120" :lines="2" />
          <span v-else class="col-sql__empty">—</span>
        </div>
        <el-tag class="col-status" :type="subStatusType(sub.status)" size="small">
          {{ subStatusLabel(sub.status) }}
        </el-tag>
        <span class="col-error" :title="sub.errorMessage || ''">{{ sub.errorMessage || '—' }}</span>
        <span class="col-confidence" :title="sub.confidence || ''">{{ sub.confidence || '-' }}</span>
        <span class="col-nodes">{{ sub.flowNodeCount ?? 0 }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import SqlPreviewCell from '../common/SqlPreviewCell.vue'

defineProps({
  batchTaskId: { type: String, default: '' },
  items: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  selectedSubTaskId: { type: String, default: '' }
})

const emit = defineEmits(['select'])

function subStatusType(status) {
  return { COMPLETED: 'success', FAILED: 'danger', SKIPPED: 'info', RUNNING: 'primary', PENDING: 'info' }[status] || 'info'
}

function subStatusLabel(status) {
  return {
    COMPLETED: '完成',
    FAILED: '失败',
    SKIPPED: '跳过',
    RUNNING: '运行中',
    PENDING: '待处理'
  }[status] || status
}
</script>

<style scoped>
.sub-task-list {
  flex: 1;
  min-height: 120px;
  overflow: auto;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
}

.sub-task-list__placeholder {
  padding: 24px 12px;
  text-align: center;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.sub-task-list__rows {
  display: flex;
  flex-direction: column;
}

.sub-task-row {
  display: grid;
  grid-template-columns: 36px minmax(0, 1.4fr) 72px minmax(0, 1fr) 64px 48px;
  gap: 8px;
  align-items: center;
  padding: 8px 10px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  cursor: pointer;
  transition: background 0.15s;
}

.sub-task-row--header {
  position: sticky;
  top: 0;
  z-index: 1;
  cursor: default;
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border-bottom: 1px solid var(--el-border-color);
}

.sub-task-row--header:hover {
  background: var(--el-fill-color-light);
}

.sub-task-row:last-child {
  border-bottom: none;
}

.sub-task-row:hover {
  background: var(--el-fill-color-light);
}

.sub-task-row.active {
  background: var(--el-color-primary-light-9);
}

.col-index {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.col-sql {
  min-width: 0;
}

.col-sql__empty {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

.col-status {
  justify-self: start;
}

.col-error {
  font-size: 12px;
  color: var(--el-color-danger);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.col-confidence,
.col-nodes {
  font-size: 12px;
  color: var(--el-text-color-regular);
  text-align: center;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
