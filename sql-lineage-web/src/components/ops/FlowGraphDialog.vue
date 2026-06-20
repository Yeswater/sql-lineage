<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    width="min(92%, 1280px)"
    top="4vh"
    destroy-on-close
    class="flow-graph-dialog"
    append-to-body
  >
    <template #header>
      <div class="dialog-header">
        <span class="dialog-title">{{ dialogTitle }}</span>
      </div>
    </template>
    <div class="dialog-body">
      <FlowTrackingDetailPanel
        v-if="visible"
        :batch-task-id="taskId"
        :sub-task-id="subTaskId"
        :analysis-id="analysisId"
        :sub-task-sql="subTaskSql"
        :sub-task-status="subTaskStatus"
        :sub-task-index="subTaskIndex"
      />
    </div>
  </el-dialog>
</template>

<script setup>
import { computed } from 'vue'
import FlowTrackingDetailPanel from './FlowTrackingDetailPanel.vue'

const props = defineProps({
  visible: { type: Boolean, default: false },
  taskId: { type: String, default: '' },
  subTaskId: { type: String, default: '' },
  analysisId: { type: [Number, String], default: null },
  subTaskSql: { type: String, default: '' },
  subTaskStatus: { type: String, default: '' },
  subTaskIndex: { type: [Number, String], default: null }
})
defineEmits(['update:visible'])

const dialogTitle = computed(() =>
  props.subTaskId ? '子任务 StateGraph 流程详情' : 'StateGraph 流程详情'
)
</script>

<style scoped>
.flow-graph-dialog :deep(.el-dialog__body) {
  padding: 0 16px 16px;
  height: min(72vh, 680px);
}

.dialog-header {
  padding-right: 28px;
}

.dialog-title {
  font-size: 16px;
  font-weight: 600;
}

.dialog-body {
  height: 100%;
  min-height: 480px;
}
</style>
