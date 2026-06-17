<template>
  <el-main>
    <el-card shadow="never">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <span><strong>服务线程池运行状态</strong></span>
          <el-button size="small" @click="fetchData" :loading="loading">
            <el-icon><Refresh /></el-icon> 刷新
          </el-button>
        </div>
      </template>

      <div v-loading="loading">
        <el-row :gutter="16">
          <el-col :span="12" v-for="pool in pools" :key="pool.poolName">
            <el-card shadow="hover" style="margin-bottom: 16px">
              <template #header>
                <div style="display: flex; align-items: center; justify-content: space-between">
                  <strong>{{ poolNameLabel(pool.poolName) }}</strong>
                  <el-tag :type="pool.terminated ? 'danger' : 'success'" size="small">
                    {{ pool.terminated ? '已终止' : '运行中' }}
                  </el-tag>
                </div>
              </template>

              <el-descriptions :column="2" border size="small">
                <el-descriptions-item label="活跃线程数">
                  <el-tag :type="pool.activeCount > pool.corePoolSize ? 'warning' : 'success'" size="small">
                    {{ pool.activeCount }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="核心线程数">{{ pool.corePoolSize }}</el-descriptions-item>
                <el-descriptions-item label="最大线程数">{{ pool.maximumPoolSize }}</el-descriptions-item>
                <el-descriptions-item label="历史最大线程数">{{ pool.largestPoolSize }}</el-descriptions-item>
                <el-descriptions-item label="队列任务数">
                  <el-tag :type="pool.queueSize > 100 ? 'danger' : 'info'" size="small">
                    {{ pool.queueSize }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="队列剩余容量">{{ pool.queueRemainingCapacity }}</el-descriptions-item>
                <el-descriptions-item label="已完成任务数">{{ pool.completedTaskCount }}</el-descriptions-item>
                <el-descriptions-item label="总任务数">{{ pool.taskCount }}</el-descriptions-item>
              </el-descriptions>

              <!-- 线程池负载进度 -->
              <div style="margin-top: 12px">
                <div style="display: flex; justify-content: space-between; font-size: 12px; margin-bottom: 4px">
                  <span>线程利用率</span>
                  <span>{{ utilizationPercent(pool) }}%</span>
                </div>
                <el-progress
                  :percentage="utilizationPercent(pool)"
                  :status="utilizationStatus(pool)"
                  :stroke-width="12"
                  striped
                  striped-flow
                />
              </div>

              <div style="margin-top: 8px">
                <div style="display: flex; justify-content: space-between; font-size: 12px; margin-bottom: 4px">
                  <span>队列使用率</span>
                  <span>{{ queuePercent(pool) }}%</span>
                </div>
                <el-progress
                  :percentage="queuePercent(pool)"
                  :status="queuePercent(pool) > 80 ? 'exception' : ''"
                  :stroke-width="12"
                />
              </div>
            </el-card>
          </el-col>
        </el-row>

        <el-empty v-if="!pools.length && !loading" description="暂无线程池数据" />
      </div>
    </el-card>
  </el-main>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { getThreadPoolStatus } from '../api/system'
import { Refresh } from '@element-plus/icons-vue'

const loading = ref(false)
const pools = ref([])
let refreshTimer = null

function poolNameLabel(name) {
  const map = {
    'sql-analysis-executor': 'SQL 分析线程池',
    'ai-call-executor': 'AI 调用线程池'
  }
  return map[name] || name
}

function utilizationPercent(pool) {
  if (pool.maximumPoolSize === 0) return 0
  return Math.round((pool.activeCount / pool.maximumPoolSize) * 100)
}

function utilizationStatus(pool) {
  const pct = utilizationPercent(pool)
  if (pct > 80) return 'exception'
  if (pct > 50) return 'warning'
  return 'success'
}

function queuePercent(pool) {
  const total = pool.queueSize + pool.queueRemainingCapacity
  if (total === 0) return 0
  return Math.round((pool.queueSize / total) * 100)
}

async function fetchData() {
  loading.value = true
  try {
    const res = await getThreadPoolStatus()
    pools.value = res.data || []
  } catch (e) {
    console.error('获取线程池状态失败:', e)
    pools.value = []
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchData()
  // 每 10 秒自动刷新
  refreshTimer = setInterval(fetchData, 10000)
})

onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>
