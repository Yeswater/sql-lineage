<template>
  <el-table
    v-bind="$attrs"
    :data="data"
    :stripe="stripe"
    :size="size"
    :fit="fit"
    :border="border"
    :class="tableClass"
  >
    <slot />
  </el-table>
</template>

<script setup>
import { computed, useAttrs } from 'vue'

defineOptions({ inheritAttrs: false })

const props = defineProps({
  /** 表格数据 */
  data: { type: Array, default: () => [] },
  /** 斑马纹，默认开启 */
  stripe: { type: Boolean, default: true },
  /** 紧凑尺寸，默认 small */
  size: { type: String, default: 'small' },
  /** 列宽是否撑满容器，全宽列表页 true，嵌入面板 false */
  fit: { type: Boolean, default: true },
  /** 按内容收缩（嵌入面板），配合 fit=false */
  contentFit: { type: Boolean, default: false },
  /** 列宽拖拽（默认开启，与全局 ElTable 一致） */
  border: { type: Boolean, default: true }
})

const attrs = useAttrs()

const tableClass = computed(() => {
  const extra = attrs.class
  const classes = []
  if (extra) {
    if (typeof extra === 'string') classes.push(extra)
    else if (Array.isArray(extra)) classes.push(...extra)
    else if (typeof extra === 'object') {
      Object.entries(extra).forEach(([key, val]) => {
        if (val) classes.push(key)
      })
    }
  }
  if (props.contentFit) classes.push('el-table--content-fit')
  classes.push('app-table--resizable')
  return classes
})
</script>
