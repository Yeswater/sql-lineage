<template>
  <div class="analyze-panel">
    <div class="panel-header">
      <strong>SQL 分析</strong>
      <el-radio-group v-model="localMode" size="small" @change="handleModeChange">
        <el-radio-button value="lineage">血缘分析</el-radio-button>
        <el-radio-button value="field">字段分析</el-radio-button>
      </el-radio-group>
    </div>
    <div class="panel-body">
      <el-input
        v-model="sql"
        type="textarea"
        :rows="4"
        placeholder="请输入 SQL 语句，或拖拽 SQL 文件到此处..."
        :disabled="analyzing"
      />
      <div class="panel-actions">
        <el-button
          type="primary"
          :disabled="!sql.trim() || analyzing"
          :loading="analyzing"
          @click="handleAnalyze"
        >
          {{ analyzing ? '分析中...' : '开始分析' }}
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  analyzing: { type: Boolean, default: false },
  mode: { type: String, default: 'lineage' }
})

const emit = defineEmits(['analyze', 'update:mode'])

const sql = ref('')
const localMode = ref(props.mode)

watch(() => props.mode, (val) => { localMode.value = val })

function handleModeChange(val) {
  emit('update:mode', val)
}

function handleAnalyze() {
  if (!sql.value.trim()) return
  emit('analyze', sql.value)
}
</script>

<style scoped>
.analyze-panel { margin-bottom: 16px; }
.panel-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.panel-body { display: flex; flex-direction: column; gap: 12px; }
.panel-actions { display: flex; justify-content: flex-end; }
</style>
