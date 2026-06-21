<template>
  <div class="ali-form-panel">
    <h2 v-if="title" class="ali-form-panel__title">{{ title }}</h2>
    <p v-if="description" class="ali-form-panel__desc">{{ description }}</p>
    <slot />
    <footer v-if="$slots.footer" class="ali-form-panel__foot">
      <slot name="footer" />
    </footer>
  </div>
</template>

<script setup>
defineProps({
  /** 面板标题 */
  title: { type: String, required: true },
  /** 副标题说明 */
  description: { type: String, default: '' }
})
</script>
