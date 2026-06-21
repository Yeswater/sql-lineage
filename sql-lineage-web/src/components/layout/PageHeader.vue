<template>
  <header class="page-header">
    <div class="page-header__left">
      <h1 class="page-header__title">{{ title }}</h1>
      <p v-if="subtitle" class="page-header__subtitle">{{ subtitle }}</p>
      <slot name="extra" />
    </div>
    <div v-if="$slots.actions" class="page-header__actions">
      <slot name="actions" />
    </div>
  </header>
</template>

<script setup>
defineProps({
  /** 页面主标题 */
  title: { type: String, required: true },
  /** 一行辅助说明 */
  subtitle: { type: String, default: '' }
})
</script>
