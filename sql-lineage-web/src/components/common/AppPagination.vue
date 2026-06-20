<template>
  <div class="pagination-row">
    <el-pagination
      v-model:current-page="innerPage"
      v-model:page-size="innerSize"
      :total="total"
      :page-sizes="pageSizes"
      :layout="layout"
      background
      @size-change="emitChange"
      @current-change="emitChange"
    />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { DEFAULT_PAGE_SIZE, DEFAULT_PAGE_SIZES, DEFAULT_PAGINATION_LAYOUT } from '../../shared/pagination'

const props = defineProps({
  currentPage: { type: Number, default: 1 },
  pageSize: { type: Number, default: DEFAULT_PAGE_SIZE },
  total: { type: Number, default: 0 },
  pageSizes: { type: Array, default: () => [...DEFAULT_PAGE_SIZES] },
  layout: { type: String, default: DEFAULT_PAGINATION_LAYOUT }
})

const emit = defineEmits(['update:currentPage', 'update:pageSize', 'change'])

const innerPage = computed({
  get: () => props.currentPage,
  set: (v) => emit('update:currentPage', v)
})

const innerSize = computed({
  get: () => props.pageSize,
  set: (v) => emit('update:pageSize', v)
})

function emitChange() {
  emit('change')
}
</script>

<style scoped>
.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
