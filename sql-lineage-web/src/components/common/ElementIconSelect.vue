<template>
  <el-select
    :model-value="modelValue"
    filterable
    clearable
    placeholder="选择图标"
    class="element-icon-select"
    @update:model-value="emit('update:modelValue', $event ?? '')"
  >
    <template #prefix>
      <el-icon v-if="modelValue && selectedIcon" class="element-icon-select__prefix">
        <component :is="selectedIcon" />
      </el-icon>
    </template>
    <el-option
      v-for="name in ELEMENT_PLUS_ICON_NAMES"
      :key="name"
      :label="name"
      :value="name"
    >
      <span class="element-icon-select__option">
        <el-icon><component :is="resolveElementPlusIcon(name)" /></el-icon>
        <span class="element-icon-select__name">{{ name }}</span>
      </span>
    </el-option>
  </el-select>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { ELEMENT_PLUS_ICON_NAMES, resolveElementPlusIcon } from '@/shared/elementPlusIcons'

defineOptions({ name: 'ElementIconSelect' })

const props = defineProps({
  /** 图标英文名 */
  modelValue: { type: String, default: '' }
})

const emit = defineEmits<{
  'update:modelValue': [value: string]
}>()

const selectedIcon = computed(() => resolveElementPlusIcon(props.modelValue))
</script>

<style scoped>
.element-icon-select {
  width: 100%;
}

.element-icon-select__prefix {
  font-size: 16px;
}

.element-icon-select__option {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.element-icon-select__name {
  font-size: var(--font-body, 14px);
}
</style>
