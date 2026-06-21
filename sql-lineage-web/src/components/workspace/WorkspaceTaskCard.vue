<template>
  <div class="task-card">
    <div class="task-card__head">
      <el-icon :size="14"><Operation /></el-icon>
      <span>分析任务已提交</span>
    </div>
    <div class="task-card__body">
      <span class="task-card__label">Task ID</span>
      <code class="task-card__id">{{ taskId }}</code>
    </div>
    <div class="task-card__actions">
      <el-button text size="small" type="primary" @click="emit('pin')">在右栏跟踪</el-button>
      <router-link :to="{ path: '/flow-tracking', query: { taskId } }">
        <el-button text size="small">打开流程跟踪</el-button>
      </router-link>
    </div>
  </div>
</template>

<script setup>
import { Operation } from '@element-plus/icons-vue'

defineProps({
  taskId: { type: String, required: true }
})

const emit = defineEmits(['pin'])
</script>

<style scoped>
.task-card {
  margin-top: 8px;
  padding: 10px 12px;
  border: 1px solid var(--el-color-success-light-5);
  border-radius: 6px;
  background: var(--el-color-success-light-9);
  font-size: 12px;
}

.task-card__head {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  color: var(--el-color-success-dark-2);
  margin-bottom: 6px;
}

.task-card__body {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.task-card__label {
  color: var(--el-text-color-secondary);
}

.task-card__id {
  font-size: 11px;
  word-break: break-all;
}

.task-card__actions {
  display: flex;
  gap: 4px;
  flex-wrap: wrap;
}
</style>
