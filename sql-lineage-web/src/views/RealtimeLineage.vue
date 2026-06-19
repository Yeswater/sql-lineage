<template>
  <div class="page-container">
    <!-- 状态栏 -->
    <div style="display: flex; gap: 24px; margin-bottom: 16px">
      <el-card shadow="never" style="flex: 1">
        <div style="display: flex; align-items: center; gap: 8px">
          <span :style="{
            width: '10px', height: '10px', borderRadius: '50%',
            background: connected ? '#67c23a' : '#bbb',
            display: 'inline-block'
          }" />
          <span>Kafka 连接</span>
          <el-tag :type="connected ? 'success' : 'info'" size="small">
            {{ connected ? '已连接' : '未连接' }}
          </el-tag>
        </div>
      </el-card>
      <el-card shadow="never" style="flex: 1">
        <div>
          <span style="color: #909399">延迟</span>
          <span style="margin-left: 8px; font-size: 18px; font-weight: bold; color: #303133">
            {{ latency }}
          </span>
        </div>
      </el-card>
      <el-card shadow="never" style="flex: 1">
        <div>
          <span style="color: #909399">今日已处理</span>
          <span style="margin-left: 8px; font-size: 18px; font-weight: bold; color: #303133">
            {{ todayProcessed }}
          </span>
          <span style="margin-left: 4px; color: #909399">条 SQL</span>
        </div>
      </el-card>
    </div>

    <!-- 实时 SQL 流 -->
    <el-card shadow="never">
      <template #header><strong>实时 SQL 流</strong></template>
      <el-table :data="sqlStream" border size="small" style="width: 100%" v-loading="streamLoading">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">
            {{ formatTime(row.captureTime) }}
          </template>
        </el-table-column>
        <el-table-column prop="source" label="来源" width="140" />
        <el-table-column label="SQL 摘要" min-width="400">
          <template #default="{ row }">
            <div style="font-family: monospace; font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis">
              {{ truncateSql(row.sqlText) }}
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="latencyMs" label="延迟" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.latencyMs < 1000 ? 'success' : row.latencyMs < 5000 ? 'warning' : 'danger'" size="small">
              {{ row.latencyMs }}ms
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
      <div style="margin-top: 12px; text-align: center">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          layout="prev, pager, next"
          small
          @current-change="loadSqlStream"
        />
      </div>
    </el-card>

    <!-- 实时数据流图（静态示意） -->
    <el-card shadow="never" style="margin-top: 16px">
      <template #header><strong>实时数据流图</strong></template>
      <div class="stream-chart-placeholder">
        <div style="text-align: center">
          <el-icon :size="48"><Connection /></el-icon>
          <p style="margin-top: 8px">实时数据流图将在有数据时动态渲染</p>
          <p class="chart-hint">基于最近 50 条 SQL 的血缘关系自动生成</p>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { Connection } from '@element-plus/icons-vue'
import { getRealtimeStats, getRealtimeSqlStream } from '../api/ai'

const connected = ref(false)
const latency = ref('-')
const todayProcessed = ref(0)
const sqlStream = ref([])
const streamLoading = ref(false)
const page = ref(1)
const size = ref(15)
const total = ref(0)

let pollTimer = null

onMounted(() => {
  loadStats()
  loadSqlStream()
  // 每 15 秒自动刷新
  pollTimer = setInterval(() => {
    loadStats()
    loadSqlStream()
  }, 15000)
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
})

async function loadStats() {
  try {
    const data = await getRealtimeStats()
    connected.value = data.connected
    todayProcessed.value = data.todayProcessed || 0
    latency.value = data.pendingQueueSize > 0 ? `${data.pendingQueueSize} 待处理` : '-'
  } catch {
    // 静默失败
  }
}

async function loadSqlStream() {
  streamLoading.value = true
  try {
    const data = await getRealtimeSqlStream({ page: page.value, size: size.value })
    sqlStream.value = data?.records || data || []
  } catch {
    // 静默失败
  } finally {
    streamLoading.value = false
  }
}

function formatTime(t) {
  if (!t) return '-'
  const d = new Date(t)
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

function truncateSql(sql) {
  if (!sql) return ''
  return sql.length > 80 ? sql.substring(0, 80) + '...' : sql
}
</script>

<style scoped>
.stream-chart-placeholder {
  width: 100%;
  height: 400px;
  background: var(--el-fill-color-light, #f5f7fa);
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-secondary, #909399);
}

.chart-hint {
  font-size: 12px;
  color: var(--el-text-color-placeholder, #c0c4cc);
}
</style>
