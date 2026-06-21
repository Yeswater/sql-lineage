<template>
  <div class="app-empty">
    <el-icon v-if="icon" class="app-empty__icon"><component :is="icon" /></el-icon>
    <p class="app-empty__text">{{ description }}</p>
    <slot />
  </div>
</template>

<script setup>
defineProps({
  /** 空状态说明文案 */
  description: { type: String, default: '暂无数据' },
  /** Element Plus 图标组件 */
  icon: { type: [Object, Function], default: null }
})
</script>
