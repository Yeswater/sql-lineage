<template>
  <div class="tool-call-card">
    <div class="tool-call-card__head">
      <el-icon :size="14"><Tools /></el-icon>
      <span class="tool-call-card__title">{{ toolCall.toolLabel || toolCall.toolName }}</span>
    </div>
    <div v-if="toolCall.parametersSummary" class="tool-call-card__row">
      <span class="tool-call-card__label">参数</span>
      <span class="tool-call-card__value">{{ toolCall.parametersSummary }}</span>
    </div>
    <div v-if="toolCall.resultSummary" class="tool-call-card__row">
      <span class="tool-call-card__label">结果</span>
      <span class="tool-call-card__value tool-call-card__value--mono">{{ toolCall.resultSummary }}</span>
    </div>
    <div v-if="toolCall.linkPath" class="tool-call-card__actions">
      <router-link :to="toolCall.linkPath">
        <el-button text size="small" type="primary">查看详情</el-button>
      </router-link>
    </div>
  </div>
</template>

<script setup>
import { Tools } from '@element-plus/icons-vue'

defineProps({
  toolCall: { type: Object, required: true }
})
</script>

<style scoped>
.tool-call-card {
  margin-top: 8px;
  padding: 8px 10px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
  font-size: 12px;
}

.tool-call-card__head {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 6px;
  font-weight: 600;
  color: var(--el-color-primary);
}

.tool-call-card__row {
  display: flex;
  gap: 8px;
  margin-bottom: 4px;
  line-height: 1.5;
}

.tool-call-card__label {
  flex-shrink: 0;
  color: var(--el-text-color-secondary);
  width: 32px;
}

.tool-call-card__value {
  flex: 1;
  word-break: break-word;
  color: var(--el-text-color-primary);
}

.tool-call-card__value--mono {
  font-family: ui-monospace, monospace;
  font-size: 11px;
}

.tool-call-card__actions {
  margin-top: 4px;
}
</style>
