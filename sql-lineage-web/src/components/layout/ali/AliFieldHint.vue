<template>
  <p v-if="text" class="ali-field-hint">{{ text }}</p>
</template>

<script setup>
defineProps({
  /** 字段说明文案 */
  text: { type: String, default: '' }
})
</script>
