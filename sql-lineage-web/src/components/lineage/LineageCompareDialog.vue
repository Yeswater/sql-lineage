<template>
  <el-dialog v-model="visible" title="分析对比 · AI 解读" width="760px" destroy-on-close>
    <el-form inline label-width="88px">
      <el-form-item label="左分析 ID">
        <el-input-number v-model="leftId" :min="1" size="small" />
      </el-form-item>
      <el-form-item label="右分析 ID">
        <el-input-number v-model="rightId" :min="1" size="small" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="loading" @click="runCompare">对比解读</el-button>
      </el-form-item>
    </el-form>

    <div v-loading="loading">
      <template v-if="result">
        <el-alert :title="result.summary" type="info" :closable="false" show-icon style="margin-bottom: 12px" />
        <el-tabs v-model="activeTab">
          <el-tab-pane label="AI 解读" name="interpret">
            <div v-if="result.riskNotes?.length" class="compare-section">
              <div class="compare-label">风险说明</div>
              <ul><li v-for="(n, i) in result.riskNotes" :key="i">{{ n }}</li></ul>
            </div>
          </el-tab-pane>
          <el-tab-pane :label="`新增 (${result.added?.length || 0})`" name="added">
            <el-table :data="edgeRows(result.added)" stripe size="small" style="width: 100%">
              <el-table-column prop="edge" label="血缘边" min-width="320" show-overflow-tooltip />
            </el-table>
          </el-tab-pane>
          <el-tab-pane :label="`删除 (${result.removed?.length || 0})`" name="removed">
            <el-table :data="edgeRows(result.removed)" stripe size="small" style="width: 100%">
              <el-table-column prop="edge" label="血缘边" min-width="320" show-overflow-tooltip />
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </template>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { interpretLineageCompare, type CompareInterpretResult } from '../../api/ai'

const visible = ref(false)
const loading = ref(false)
const leftId = ref<number | null>(null)
const rightId = ref<number | null>(null)
const result = ref<CompareInterpretResult | null>(null)
const activeTab = ref('interpret')

function edgeRows(edges?: string[]) {
  return (edges || []).map(edge => ({ edge }))
}

function open(left?: number, right?: number) {
  leftId.value = left ?? null
  rightId.value = right ?? null
  result.value = null
  activeTab.value = 'interpret'
  visible.value = true
  if (left && right) {
    runCompare()
  }
}

async function runCompare() {
  if (!leftId.value || !rightId.value) {
    ElMessage.warning('请输入两个分析 ID')
    return
  }
  loading.value = true
  try {
    result.value = await interpretLineageCompare(leftId.value, rightId.value)
  } catch {
    ElMessage.error('对比解读失败')
  } finally {
    loading.value = false
  }
}

defineExpose({ open })
</script>

<style scoped>
.compare-section {
  margin-bottom: 12px;
}

.compare-label {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 6px;
}

.compare-section ul {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
}
</style>
