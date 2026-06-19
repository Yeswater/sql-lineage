<template>
  <div class="page-container">
    <!-- 统计卡片 -->
    <el-row :gutter="16" style="margin-bottom: 16px">
      <el-col :span="6" v-for="card in statCards" :key="card.label">
        <el-card shadow="hover" :body-style="{ padding: '20px' }">
          <div style="display: flex; align-items: center; justify-content: space-between">
            <div>
              <div style="font-size: 12px; color: #909399">{{ card.label }}</div>
              <div style="font-size: 28px; font-weight: 700; margin-top: 4px">{{ card.value }}</div>
            </div>
            <el-icon :size="36" :color="card.color">
              <component :is="card.icon" />
            </el-icon>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <!-- 快速分析 -->
      <el-col :span="14">
        <el-card shadow="never">
          <template #header><strong>快速分析</strong></template>
          <div style="display: flex; gap: 8px; margin-bottom: 12px">
            <el-select v-model="analyzeMode" size="small" style="width: 140px">
              <el-option label="混合模式" value="HYBRID" />
              <el-option label="仅解析器" value="PARSER_ONLY" />
              <el-option label="仅 AI" value="AI_ONLY" />
            </el-select>
            <el-switch v-model="enableAiEnhance" active-text="AI增强" inactive-text="" size="small" />
          </div>
          <el-input v-model="newSql" type="textarea" :rows="6" placeholder="请输入 SQL 语句..." />
          <div style="margin-top: 12px; display: flex; justify-content: flex-end">
            <el-button type="primary" :loading="analyzing" @click="handleAnalyze">
              {{ analyzing ? '分析中...' : '开始分析' }}
            </el-button>
          </div>
          <div v-if="analysisResult" style="margin-top: 12px">
            <el-divider />
            <h4>分析结果</h4>
            <p><strong>摘要：</strong>{{ analysisResult.summary }}</p>
            <p v-if="analysisResult.sourceTables?.length">
              <strong>源表：</strong>
              <el-tag v-for="t in analysisResult.sourceTables" :key="t.tableName" size="small" style="margin: 0 4px 4px 0">
                {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
              </el-tag>
            </p>
            <p v-if="analysisResult.targetTables?.length">
              <strong>目标表：</strong>
              <el-tag v-for="t in analysisResult.targetTables" :key="t.tableName" type="success" size="small" style="margin: 0 4px 4px 0">
                {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
              </el-tag>
            </p>
          </div>
        </el-card>
      </el-col>

      <!-- 最近分析 -->
      <el-col :span="10">
        <el-card shadow="never">
          <template #header>
            <div style="display: flex; justify-content: space-between">
              <strong>最近分析</strong>
              <el-button size="small" link @click="$router.push('/analyses')">查看全部</el-button>
            </div>
          </template>
          <div v-if="recentAnalyses.length">
            <div v-for="item in recentAnalyses" :key="item.id"
              style="padding: 8px 0; border-bottom: 1px solid #f0f0f0; cursor: pointer;"
              @click="$router.push(`/analyses/${item.id}`)">
              <div style="font-size: 12px; color: #999">{{ formatTime(item.createdAt) }}</div>
              <div style="font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;">
                {{ item.originalSql?.substring(0, 80) }}...
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无分析记录" :image-size="80" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { listAnalyses, analyzeSql, getDashboardStats } from '../api/lineage'
import { useAnalysisStore } from '../stores/analysisStore'
import { ElMessage } from 'element-plus'

const analysisStore = useAnalysisStore()

const analyzeMode = computed({
  get: () => analysisStore.analyzeMode,
  set: (v) => analysisStore.setAnalyzeMode(v)
})
const enableAiEnhance = computed({
  get: () => analysisStore.enableAiEnhance,
  set: (v) => analysisStore.enableAiEnhance = v
})

const newSql = ref('')
const analyzing = ref(false)
const analysisResult = ref(null)
const recentAnalyses = ref([])

const statCards = ref([
  { label: '分析总数', value: 0, icon: 'DataAnalysis', color: '#409eff' },
  { label: '今日新增', value: 0, icon: 'TrendCharts', color: '#67c23a' },
  { label: '涉及表数', value: 0, icon: 'Collection', color: '#e6a23c' },
  { label: '错误数', value: 0, icon: 'WarningFilled', color: '#f56c6c' },
])

function formatTime(t) {
  return t ? new Date(t).toLocaleString('zh-CN') : '-'
}

async function fetchRecent() {
  try {
    const res = await listAnalyses(1, 5)
    if (res && res.data) recentAnalyses.value = res.data.records || []
  } catch (e) { recentAnalyses.value = [] }
}

async function handleAnalyze() {
  if (!newSql.value.trim()) { ElMessage.warning('请输入 SQL 语句'); return }
  analyzing.value = true
  analysisResult.value = null
  try {
    const res = await analyzeSql(newSql.value)
    analysisResult.value = res.data
    ElMessage.success('分析完成')
    fetchRecent()
  } catch (e) { /* 错误由拦截器处理 */ }
  finally { analyzing.value = false }
}

onMounted(async () => {
  try {
    const stats = await getDashboardStats()
    if (stats && stats.data) {
      statCards.value = [
        { label: '分析总数', value: stats.data.totalAnalyses ?? 0, icon: 'DataAnalysis', color: '#409eff' },
        { label: '今日新增', value: stats.data.todayAnalyses ?? 0, icon: 'TrendCharts', color: '#67c23a' },
        { label: '涉及表数', value: stats.data.tableCount ?? 0, icon: 'Collection', color: '#e6a23c' },
        { label: '错误数', value: stats.data.errorCount ?? 0, icon: 'WarningFilled', color: '#f56c6c' },
      ]
    }
  } catch (e) { /* 错误由拦截器处理 */ }
  await fetchRecent()
})
</script>
