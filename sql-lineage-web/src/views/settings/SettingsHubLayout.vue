<template>
  <div class="page-container ali-hub ali-hub--sidebar-nav">
    <div class="page-shell__breadcrumb">
      <AppBreadcrumb />
    </div>
    <div class="ali-hub__content ali-hub__content--full">
      <div class="ali-hub__content-inner">
        <router-view />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import AppBreadcrumb from '../../components/layout/AppBreadcrumb.vue'
</script>

<style scoped>
.ali-hub--sidebar-nav .ali-hub__content--full {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.ali-hub--sidebar-nav .ali-hub__content-inner {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}
</style>
