<template>
  <div ref="wrapRef" class="table-scroll-wrap">
    <slot :table-height="tableHeight" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useTableScrollHeight } from '../../composables/useTableScrollHeight'

const wrapRef = ref(null)
const { tableHeight, remeasure } = useTableScrollHeight(wrapRef)

defineExpose({ remeasure })
</script>

<style scoped>
.table-scroll-wrap {
  height: 100%;
  min-height: 0;
  overflow: hidden;
}
</style>
