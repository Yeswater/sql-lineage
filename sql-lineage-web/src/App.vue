<template>
  <router-view />
</template>

<script setup>
/** 根组件：仅承载路由视图，布局由 MainLayout 负责 */
</script>

<style>
@import './styles/layout.css';
@import './styles/variables.css';

body {
  margin: 0;
  font-family: 'Helvetica Neue', Arial, sans-serif;
  background: var(--color-bg-primary, #ffffff);
  color: var(--color-text-primary, #303133);
}
</style>
