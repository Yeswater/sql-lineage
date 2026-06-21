<template>
  <div class="filter-bar">
    <div v-if="collapsible" class="filter-bar__toolbar">
      <span
        class="filter-bar__toggle"
        role="button"
        tabindex="0"
        @click="expanded = !expanded"
        @keydown.enter="expanded = !expanded"
      >
        <el-icon><component :is="expanded ? ArrowUp : ArrowDown" /></el-icon>
        {{ expanded ? '收起筛选' : '展开筛选' }}
        <el-tag v-if="!expanded && activeCount > 0" size="small" type="info" effect="plain">
          已选 {{ activeCount }} 项
        </el-tag>
      </span>
    </div>
    <div v-show="!collapsible || expanded" class="filter-bar__panel">
      <slot />
      <div v-if="$slots.actions" class="filter-bar__actions">
        <slot name="actions" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ArrowDown, ArrowUp } from '@element-plus/icons-vue'

const props = defineProps({
  /** 筛选项较多时启用折叠 */
  collapsible: { type: Boolean, default: false },
  /** 折叠态下是否默认展开 */
  defaultExpanded: { type: Boolean, default: false },
  /** 已激活筛选数量（折叠态展示角标） */
  activeCount: { type: Number, default: 0 }
})

const expanded = ref(!props.collapsible || props.defaultExpanded)

watch(
  () => props.collapsible,
  (val) => {
    if (!val) expanded.value = true
  }
)
</script>
