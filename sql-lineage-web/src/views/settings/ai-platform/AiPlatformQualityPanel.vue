<template>
  <div>
    <AiPlatformDocSection :doc="AI_PLATFORM_QUALITY_DOC" />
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
      <el-empty v-else description="暂无指标数据" :image-size="72" />
      <el-button size="small" style="margin-top: 10px" @click="loadMetrics">刷新指标</el-button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import AiPlatformDocSection from '../../../components/settings/AiPlatformDocSection.vue'
import { AI_PLATFORM_QUALITY_DOC } from '../../../shared/aiPlatformDocs'
import { getAiQualityMetrics } from '../../../api/ai'

const metrics = ref(null)
const metricsLoading = ref(false)

function pct(v) {
  if (v == null) return '-'
  return `${(v * 100).toFixed(1)}%`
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

onMounted(loadMetrics)
</script>
