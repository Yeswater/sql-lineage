<template>
  <el-card shadow="never">
    <template #header><strong>线程池状态</strong></template>

    <div v-if="pools.length === 0 && !loading" class="empty-state">
      <el-empty description="暂无线程池数据" />
    </div>

    <div v-loading="loading" v-else class="pool-list">
      <div v-for="pool in pools" :key="pool.name" class="pool-card">
        <div class="pool-name">{{ pool.name }}</div>
        <div class="pool-metrics">
          <span class="metric">活跃: {{ pool.active }}/{{ pool.max }}</span>
          <span class="metric">队列: {{ pool.queueSize }}/{{ pool.queueCapacity }}</span>
          <span class="metric">已完成: {{ formatNumber(pool.completed) }}</span>
        </div>
        <div class="pool-utilization">
          <el-progress :percentage="pool.utilization" :stroke-width="10" :color="utilColor(pool.utilization)" />
          <span class="util-label">利用率 {{ pool.utilization }}%</span>
        </div>
      </div>

      <el-alert
        title="系统自动管理线程池，无需手动调整"
        type="info"
        :closable="false"
        show-icon
        style="margin-top: 16px"
      />
    </div>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'

const loading = ref(false)
const pools = ref([])

function formatNumber(num) {
  if (!num) return '0'
  return num.toLocaleString()
}

function utilColor(percent) {
  if (percent >= 80) return '#f56c6c'
  if (percent >= 50) return '#e6a23c'
  return '#67c23a'
}

async function fetchData() {
  loading.value = true
  try {
    const { default: api } = await import('../../api/request')
    // 复用健康检查接口
    const health = await api.get('/system/health/summary')
    pools.value = health.threadPools || []
  } catch { pools.value = [] }
  finally { loading.value = false }
}

onMounted(fetchData)
</script>

<style scoped>
.pool-list { display: flex; flex-direction: column; gap: 16px; }
.pool-card {
  padding: 16px;
  border: 1px solid var(--el-border-color-light, #ebeef5);
  border-radius: 8px;
}
.pool-name { font-weight: 600; font-size: 14px; margin-bottom: 8px; }
.pool-metrics { display: flex; gap: 24px; margin-bottom: 12px; font-size: 13px; color: var(--el-text-color-secondary, #606266); }
.pool-utilization { display: flex; align-items: center; gap: 12px; }
.util-label { font-size: 12px; color: var(--el-text-color-secondary, #606266); min-width: 80px; }
.empty-state { padding: 40px 0; }
</style>
