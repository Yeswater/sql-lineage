<template>
  <AliFormPanel
    title="AI 分析配置"
    description="控制 AI 参与分析的参数；模型 Provider 请在「系统管理 → 模型资源」维护。"
  >
    <el-form label-width="140px" label-position="left">
      <el-form-item label="AI 输入 SQL 上限">
        <el-input-number
          v-model="aiMaxInputSqlLength"
          :min="4096"
          :max="65536"
          :step="1024"
          style="width: 200px"
          @change="onAiMaxSqlLengthChange"
        />
        <span class="form-unit">字符</span>
        <AliFieldHint :text="desc('ai_max_input_sql_length')" />
      </el-form-item>
    </el-form>

    <div class="ali-form-panel__section-title">当前模型</div>
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="模型名称">deepseek-v4-flash</el-descriptions-item>
      <el-descriptions-item label="温度参数">0.1</el-descriptions-item>
      <el-descriptions-item label="API 地址">https://api.deepseek.com</el-descriptions-item>
      <el-descriptions-item label="状态"><el-tag type="success" size="small">已连接</el-tag></el-descriptions-item>
    </el-descriptions>

    <div class="ali-form-panel__section-title">AI 质量看板</div>
    <div v-loading="metricsLoading">
      <el-descriptions v-if="metrics" :column="2" border size="small">
        <el-descriptions-item label="分析总数">{{ metrics.totalAnalyses }}</el-descriptions-item>
        <el-descriptions-item label="CONFLICT 率">{{ pct(metrics.conflictRate) }}</el-descriptions-item>
        <el-descriptions-item label="HYBRID 率">{{ pct(metrics.hybridRate) }}</el-descriptions-item>
        <el-descriptions-item label="失败率">{{ pct(metrics.failureRate) }}</el-descriptions-item>
        <el-descriptions-item label="待审冲突">{{ metrics.pendingConflictReviews }}</el-descriptions-item>
        <el-descriptions-item label="人工采纳率">{{ pct(metrics.adoptionRate) }}</el-descriptions-item>
        <el-descriptions-item label="今日 AI 调用">{{ metrics.todayAiCallCount }}</el-descriptions-item>
        <el-descriptions-item label="AI P95 延迟">{{ metrics.p95AiLatencyMs }} ms</el-descriptions-item>
      </el-descriptions>
      <el-button size="small" style="margin-top: 10px" @click="loadMetrics">刷新指标</el-button>
    </div>

    <div class="ali-form-panel__section-title">Prompt 版本（只读）</div>
    <el-table v-loading="promptsLoading" :data="prompts" stripe size="small" style="width: 100%">
      <el-table-column prop="label" label="类型" width="120" />
      <el-table-column prop="promptKey" label="配置键" min-width="180" show-overflow-tooltip />
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column prop="contentPreview" label="内容预览" min-width="240" show-overflow-tooltip />
    </el-table>
  </AliFormPanel>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import AliFormPanel from '../../components/layout/ali/AliFormPanel.vue'
import AliFieldHint from '../../components/layout/ali/AliFieldHint.vue'
import { getAiQualityMetrics, listPromptVersions } from '../../api/ai'
import { useAnalysisStore } from '../../stores/analysisStore'
import { useSettingsConfigDesc } from '../../composables/useSettingsConfigDesc'

const analysisStore = useAnalysisStore()
const { aiMaxInputSqlLength } = storeToRefs(analysisStore)
const { desc } = useSettingsConfigDesc()

const metrics = ref(null)
const metricsLoading = ref(false)
const prompts = ref([])
const promptsLoading = ref(false)

function pct(v) {
  if (v == null) return '-'
  return `${(v * 100).toFixed(1)}%`
}

function onAiMaxSqlLengthChange(value) {
  if (value == null) return
  analysisStore.setAiMaxInputSqlLength(value)
}

async function loadMetrics() {
  metricsLoading.value = true
  try {
    const res = await getAiQualityMetrics()
    metrics.value = res.data?.data ?? res.data
  } finally {
    metricsLoading.value = false
  }
}

async function loadPrompts() {
  promptsLoading.value = true
  try {
    const res = await listPromptVersions()
    prompts.value = res.data?.data?.prompts ?? res.data?.prompts ?? []
  } finally {
    promptsLoading.value = false
  }
}

onMounted(() => {
  loadMetrics()
  loadPrompts()
})
</script>

<style scoped>
@import './settings-shared.css';

.form-unit {
  margin-left: 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
</style>
