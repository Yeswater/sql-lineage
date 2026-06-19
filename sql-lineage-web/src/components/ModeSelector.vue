<template>
  <el-select v-model="currentMode" size="small" style="width: 130px" @change="handleChange">
    <el-option label="标准 SQL" value="SQL" />
    <el-option label="存储过程" value="PROCEDURE" />
  </el-select>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: String, default: 'SQL' }
})

const emit = defineEmits(['update:modelValue', 'change'])

const currentMode = ref(props.modelValue)

watch(() => props.modelValue, (v) => {
  currentMode.value = v
})

function handleChange(val) {
  emit('update:modelValue', val)
  emit('change', val)
}
</script>
