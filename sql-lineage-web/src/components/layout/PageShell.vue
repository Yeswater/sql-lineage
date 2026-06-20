<template>
  <div class="page-container page-shell">
    <div v-if="showBreadcrumb" class="page-shell__breadcrumb">
      <AppBreadcrumb />
    </div>
    <div v-if="$slots.header" class="page-shell__header">
      <slot name="header" />
    </div>
    <div
      class="page-shell__body"
      :class="{ 'page-shell__body--scroll': layout === 'default' }"
    >
      <template v-if="layout === 'table'">
        <div class="page-shell__table-area">
          <div class="page-shell__table-wrap">
            <slot />
          </div>
          <div v-if="$slots.footer" class="page-shell__table-footer">
            <slot name="footer" />
          </div>
        </div>
      </template>
      <template v-else>
        <slot />
      </template>
    </div>
  </div>
</template>

<script setup>
import AppBreadcrumb from './AppBreadcrumb.vue'

defineProps({
  /** table：表体滚动；fill：flex 填满；default：body 内滚动 */
  layout: {
    type: String,
    default: 'default',
    validator: v => ['table', 'fill', 'default'].includes(v)
  },
  showBreadcrumb: {
    type: Boolean,
    default: true
  }
})
</script>

<style scoped>
.page-shell__body:not(.page-shell__body--scroll) > :deep(*) {
  flex: 1;
  min-height: 0;
}
</style>
