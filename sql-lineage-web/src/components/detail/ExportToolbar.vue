<template>
  <div class="export-toolbar">
    <el-button
      :icon="Picture"
      :disabled="disabled || exporting"
      :loading="exporting && exportType === 'svg'"
      @click="$emit('export-svg')"
    >
      导出 SVG
    </el-button>
    <el-button
      :icon="Download"
      :disabled="disabled || exporting"
      :loading="exporting && exportType === 'excel'"
      @click="$emit('export-excel')"
    >
      导出 Excel
    </el-button>
    <el-button
      :icon="Document"
      :disabled="disabled || exporting"
      :loading="exporting && exportType === 'audit'"
      @click="$emit('export-audit')"
    >
      审计报告
    </el-button>
  </div>
</template>

<script setup>
import { Picture, Download, Document } from '@element-plus/icons-vue'

defineProps({
  exporting: { type: Boolean, default: false },
  exportType: { type: String, default: '' },
  disabled: { type: Boolean, default: false }
})

defineEmits(['export-svg', 'export-excel', 'export-audit'])
</script>

<style scoped>
.export-toolbar {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
</style>
