<template>
  <PageShell layout="default">
    <el-row :gutter="16" style="margin-bottom: 16px">
      <el-col :span="6" v-for="card in statCards" :key="card.label">
        <el-card shadow="hover" class="stat-card" :body-style="{ padding: '20px' }" @click="card.onClick">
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
      <el-col :span="14">
        <el-card shadow="never">
          <template #header><strong>快速分析</strong></template>
          <p class="hint">分析模式与 AI 开关请在「系统设置 → 解析引擎」中管理</p>
          <el-input v-model="newSql" type="textarea" :rows="6" placeholder="请输入 SQL 语句..." />
          <div style="margin-top: 12px; display: flex; justify-content: flex-end; gap: 8px">
            <el-button @click="$router.push({ path: '/lineage', query: { action: 'import' } })">更多导入方式</el-button>
            <el-button type="primary" :loading="submitting" @click="handleAnalyze">开始分析</el-button>
          </div>
        </el-card>
      </el-col>

      <el-col :span="10">
        <el-card shadow="never">
          <template #header>
            <div style="display: flex; justify-content: space-between">
              <strong>最近分析</strong>
              <el-button size="small" link @click="$router.push('/lineage')">查看全部</el-button>
            </div>
          </template>
          <div v-if="recentAnalyses.length">
            <div
              v-for="item in recentAnalyses"
              :key="item.id"
              class="recent-item"
              @click="$router.push(`/lineage/${item.id}`)"
            >
              <div class="recent-time">{{ formatTime(item.createdAt) }}</div>
              <SqlPreviewCell :sql="item.originalSql" :max-len="40" />
            </div>
          </div>
          <el-empty v-else description="暂无分析记录" :image-size="80" />
        </el-card>
      </el-col>
    </el-row>
  </PageShell>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listAnalyses, batchAnalyze, getDashboardStats } from '../api/lineage'
import { ElMessage } from 'element-plus'
import { notifyFlowTrackingSubmitted } from '../shared/flowTrackingHint'
import SqlPreviewCell from '../components/common/SqlPreviewCell.vue'
import PageShell from '../components/layout/PageShell.vue'
import { formatTime } from '../shared/utils'

const router = useRouter()
const newSql = ref('')
const submitting = ref(false)
const recentAnalyses = ref([])

const statCards = ref([
  { label: '分析总数', value: 0, icon: 'DataAnalysis', color: '#409eff', onClick: () => router.push('/lineage') },
  { label: '今日新增', value: 0, icon: 'TrendCharts', color: '#67c23a', onClick: () => router.push({ path: '/lineage', query: { today: '1' } }) },
  { label: '涉及表数', value: 0, icon: 'Collection', color: '#e6a23c', onClick: () => router.push('/data-browser') },
  { label: '错误数', value: 0, icon: 'WarningFilled', color: '#f56c6c', onClick: () => router.push('/ops?tab=error-logs') },
])

async function fetchRecent() {
  try {
    const res = await listAnalyses(1, 5)
    recentAnalyses.value = res?.records || []
  } catch {
    recentAnalyses.value = []
  }
}

async function handleAnalyze() {
  if (!newSql.value.trim()) {
    ElMessage.warning('请输入 SQL 语句')
    return
  }
  submitting.value = true
  try {
    const res = await batchAnalyze([newSql.value.trim()], '工作台单条分析')
    notifyFlowTrackingSubmitted(router, res?.taskId)
    newSql.value = ''
  } catch (e) {
    ElMessage.error(e?.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  try {
    const stats = await getDashboardStats()
    if (stats) {
      statCards.value[0].value = stats.totalAnalyses ?? 0
      statCards.value[1].value = stats.todayAnalyses ?? 0
      statCards.value[2].value = stats.tableCount ?? 0
      statCards.value[3].value = stats.errorCount ?? 0
    }
  } catch { /* 拦截器 */ }
  await fetchRecent()
})
</script>

<style scoped>
.stat-card { cursor: pointer; transition: transform 0.15s; }
.stat-card:hover { transform: translateY(-2px); }
.hint { margin: 0 0 12px; font-size: 12px; color: #909399; }
.recent-item { padding: 8px 0; border-bottom: 1px solid #f0f0f0; cursor: pointer; }
.recent-time { font-size: 12px; color: #999; margin-bottom: 4px; }
</style>
