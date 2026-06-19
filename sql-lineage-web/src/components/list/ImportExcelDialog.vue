<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    title="导入 Excel"
    width="500px"
    :close-on-click-modal="false"
  >
    <div class="import-content">
      <el-upload
        drag
        accept=".xlsx,.xls"
        :auto-upload="false"
        :on-change="handleFileChange"
        :limit="1"
      >
        <el-icon :size="40" class="upload-icon"><Upload /></el-icon>
        <div class="upload-text">将 Excel 文件拖拽到此处，或<em>点击选择</em></div>
      </el-upload>
      <div v-if="selectedFile" class="file-info">
        已选择: {{ selectedFile.name }}
      </div>
    </div>

    <template #footer>
      <el-button @click="$emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :disabled="!selectedFile" :loading="importing" @click="handleImport">
        {{ importing ? '导入中...' : '开始导入' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Upload } from '@element-plus/icons-vue'

defineProps({
  visible: { type: Boolean, default: false }
})

const emit = defineEmits(['update:visible', 'import-success'])

const selectedFile = ref(null)
const importing = ref(false)

function handleFileChange(file) {
  selectedFile.value = file.raw || file
}

async function handleImport() {
  if (!selectedFile.value) return
  importing.value = true
  try {
    const formData = new FormData()
    formData.append('file', selectedFile.value)
    const { default: api } = await import('../../api/request')
    const result = await api.post('/import/excel', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    ElMessage.success('导入成功')
    emit('import-success', result)
    emit('update:visible', false)
    selectedFile.value = null
  } catch {
    ElMessage.error('导入失败')
  } finally {
    importing.value = false
  }
}
</script>

<style scoped>
.import-content { display: flex; flex-direction: column; gap: 12px; }
.upload-icon { margin-bottom: 8px; }
.upload-text { font-size: 13px; color: var(--el-text-color-secondary, #606266); }
.file-info { font-size: 13px; padding: 8px; background: var(--el-color-primary-light-9, #f5f7fa); border-radius: 4px; }
</style>
