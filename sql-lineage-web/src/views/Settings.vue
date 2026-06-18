<template>
  <el-main>
    <el-card shadow="never" style="margin-bottom: 16px">
      <template #header><strong>解析引擎配置</strong></template>
      <el-form label-width="120px">
        <el-form-item label="分析模式">
          <el-select v-model="analyzeMode">
            <el-option label="AI 仅模式" value="AI_ONLY" />
            <el-option label="传统解析器仅模式" value="PARSER_ONLY" />
            <el-option label="混合模式（推荐）" value="HYBRID" />
          </el-select>
        </el-form-item>
        <el-form-item label="AI 增强">
          <el-switch v-model="enableAiEnhance" />
        </el-form-item>
        <el-form-item label="当前解析器">
          <el-tag>JSqlParser 5.0</el-tag>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never">
      <template #header><strong>AI 模型配置</strong></template>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="模型名称">deepseek-v4-pro</el-descriptions-item>
        <el-descriptions-item label="温度参数">0.1</el-descriptions-item>
        <el-descriptions-item label="API 地址">https://api.deepseek.com</el-descriptions-item>
        <el-descriptions-item label="状态"><el-tag type="success">已连接</el-tag></el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card shadow="never" style="margin-top: 16px">
      <template #header><strong>置信度颜色说明</strong></template>
      <div style="display: flex; flex-wrap: wrap; gap: 12px">
        <el-tag v-for="c in confidenceColors" :key="c.label"
          :style="{ backgroundColor: c.color, color: '#fff', border: 'none' }">
          {{ c.label }}
        </el-tag>
      </div>
    </el-card>
  </el-main>
</template>

<script setup>
import { computed } from 'vue'
import { useAnalysisStore } from '../stores/analysisStore'

const analysisStore = useAnalysisStore()

const analyzeMode = computed({
  get: () => analysisStore.analyzeMode,
  set: (v) => analysisStore.setAnalyzeMode(v)
})
const enableAiEnhance = computed({
  get: () => analysisStore.enableAiEnhance,
  set: (v) => analysisStore.toggleAiEnhance()
})

const confidenceColors = [
  { color: '#673ab7', label: '交叉验证 HYBRID' },
  { color: '#1565c0', label: '引擎-高 PARSER_HIGH' },
  { color: '#42a5f5', label: '引擎-中 PARSER_MEDIUM' },
  { color: '#2e7d32', label: 'AI-高 AI_HIGH' },
  { color: '#66bb6a', label: 'AI-中 AI_MEDIUM' },
  { color: '#ff9800', label: 'AI-低 AI_LOW' },
  { color: '#e53935', label: '冲突 CONFLICT' },
]
</script>
