<template>
  <section class="ai-platform-doc">
    <div class="ali-form-panel__section-title">{{ doc.title }}</div>
    <div class="ai-platform-doc__block">
      <h4 class="ai-platform-doc__label">原理</h4>
      <p class="ai-platform-doc__text">{{ doc.principle }}</p>
    </div>
    <div class="ai-platform-doc__block">
      <h4 class="ai-platform-doc__label">使用说明</h4>
      <ul class="ai-platform-doc__list">
        <li v-for="(line, index) in doc.usage" :key="index">{{ line }}</li>
      </ul>
    </div>
  </section>
</template>

<script setup lang="ts">
import type { AiPlatformDocBlock } from '../../shared/aiPlatformDocs'

defineProps<{
  /** 文档内容块 */
  doc: AiPlatformDocBlock
}>()
</script>

<style scoped>
.ai-platform-doc {
  margin-bottom: 16px;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--color-border-light, #e8eaed);
}

.ai-platform-doc__block {
  margin-bottom: 12px;
}

.ai-platform-doc__block:last-child {
  margin-bottom: 0;
}

.ai-platform-doc__label {
  margin: 0 0 6px;
  font-size: 13px;
  font-weight: 500;
  color: var(--color-text-primary, #303133);
}

.ai-platform-doc__text {
  margin: 0;
  font-size: var(--font-hint, 12px);
  line-height: 1.55;
  color: var(--color-text-secondary, #606266);
}

.ai-platform-doc__list {
  margin: 0;
  padding-left: 18px;
  font-size: var(--font-hint, 12px);
  line-height: 1.55;
  color: var(--color-text-secondary, #606266);
}

.ai-platform-doc__list li + li {
  margin-top: 4px;
}
</style>
