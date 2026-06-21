<template>
  <div class="ali-list-page">
    <header class="ali-list-page__head">
      <div class="ali-list-page__title-row">
        <h2 class="ali-list-page__title">{{ title }}</h2>
        <div v-if="$slots.actions" class="ali-list-page__actions">
          <slot name="actions" />
        </div>
      </div>
    <div v-if="$slots.filter" class="ali-list-page__filter filter-bar__panel">
      <slot name="filter" />
      <div v-if="$slots.filterActions" class="filter-bar__actions">
        <slot name="filterActions" />
      </div>
    </div>
    </header>
    <div class="ali-list-page__body">
      <div class="ali-list-page__table-card">
        <slot />
      </div>
    </div>
    <footer v-if="$slots.footer" class="ali-list-page__footer">
      <slot name="footer" />
    </footer>
  </div>
</template>

<script setup>
defineProps({
  /** 页面标题 */
  title: { type: String, required: true }
})
</script>
