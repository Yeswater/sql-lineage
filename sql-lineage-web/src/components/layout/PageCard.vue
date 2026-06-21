<template>
  <div class="page-card" :class="{ 'page-card--flat': flat }">
    <slot />
  </div>
</template>

<script setup>
defineProps({
  /** 是否去除卡片阴影 */
  flat: { type: Boolean, default: false }
})
</script>
