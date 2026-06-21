<template>
  <el-dialog v-model="visible" title="AI 运维诊断" width="560px" destroy-on-close>
    <div v-loading="loading">
      <template v-if="result">
        <el-alert type="info" :closable="false" show-icon :title="result.rootCauseGuess" />
        <div v-if="result.steps?.length" class="diag-section">
          <div class="diag-label">排查步骤</div>
          <ol>
            <li v-for="(s, i) in result.steps" :key="i">{{ s }}</li>
          </ol>
        </div>
        <div v-if="result.relatedMetrics?.length" class="diag-section">
          <div class="diag-label">关联指标</div>
          <el-tag v-for="(m, i) in result.relatedMetrics" :key="i" size="small" style="margin: 2px">{{ m }}</el-tag>
        </div>
      </template>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { opsDiagnose, type OpsDiagnoseResult } from '../../api/ai'

const visible = ref(false)
const loading = ref(false)
const result = ref<OpsDiagnoseResult | null>(null)

async function open(payload: { errorLogId?: number; taskId?: string }) {
  visible.value = true
  loading.value = true
  result.value = null
  try {
    result.value = await opsDiagnose(payload)
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '诊断失败')
    visible.value = false
  } finally {
    loading.value = false
  }
}

defineExpose({ open })
</script>

<style scoped>
.diag-section {
  margin-top: 12px;
}

.diag-label {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 6px;
}

.diag-section ol {
  margin: 0;
  padding-left: 20px;
  font-size: 13px;
}
</style>
