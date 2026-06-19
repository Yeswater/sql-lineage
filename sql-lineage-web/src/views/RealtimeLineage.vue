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
          <span>RocketMQ</span>
          <el-tag :type="connected ? 'success' : 'info'" size="small">
            {{ connected ? '管道活跃' : (mqOnline ? '待消费' : '未连接') }}
          </el-tag>
        </div>
      </el-card>
      <el-card shadow="never" style="flex: 1">
        <div>
          <span style="color: #909399">平均延迟</span>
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
        <el-table-column label="时间" width="150">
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

    <!-- 实时数据流图 -->
    <el-card shadow="never" style="margin-top: 16px">
      <template #header>
        <div style="display: flex; justify-content: space-between; align-items: center">
          <strong>实时数据流图</strong>
          <span style="font-size: 12px; color: #909399">
            基于最近 {{ flowGraph.eventCount || 0 }} 条 SQL · {{ flowGraph.analysisCount || 0 }} 次分析
          </span>
        </div>
      </template>
      <div v-if="flowGraph.nodes?.length" class="stream-chart-panel">
        <LineageGraph
          :nodes="flowGraphNodes"
          :relations="flowGraphRelations"
          :height="420"
        />
      </div>
      <div v-else class="stream-chart-placeholder">
        <div style="text-align: center">
          <el-icon :size="48"><Connection /></el-icon>
          <p style="margin-top: 8px">等待 RocketMQ 实时 SQL 数据…</p>
          <p class="chart-hint">消费并分析后将自动聚合表节点与字段关系</p>
        </div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { Connection } from '@element-plus/icons-vue'
import LineageGraph from '../components/LineageGraph.vue'
import { getRealtimeStats, getRealtimeSqlStream, getRealtimeFlowGraph } from '../api/ai'

const connected = ref(false)
const mqOnline = ref(false)
const latency = ref('-')
const todayProcessed = ref(0)
const sqlStream = ref([])
const streamLoading = ref(false)
const page = ref(1)
const size = ref(10)
const total = ref(0)
const flowGraph = ref({ nodes: [], relations: [], eventCount: 0, analysisCount: 0 })

/** 转为 LineageGraph 所需的 nodes 结构 */
const flowGraphNodes = computed(() =>
  (flowGraph.value.nodes || []).map(n => ({
    tableName: n.tableName,
    alias: n.alias || '',
    nodeType: n.nodeType,
    columns: n.columns || ''
  }))
)

const flowGraphRelations = computed(() => flowGraph.value.relations || [])

let pollTimer = null

onMounted(() => {
  refreshAll()
  pollTimer = setInterval(refreshAll, 15000)
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
})

async function refreshAll() {
  await Promise.all([loadStats(), loadSqlStream(true), loadFlowGraph()])
}

async function loadStats() {
  try {
    const data = await getRealtimeStats()
    connected.value = !!data.connected
    mqOnline.value = !!data.mqOnline
    todayProcessed.value = data.todayProcessed || 0
    latency.value = data.avgLatencyMs > 0 ? `${data.avgLatencyMs}ms` : '-'
  } catch {
    // 静默失败
  }
}

async function loadSqlStream(resetPage = false) {
  if (resetPage) {
    page.value = 1
  }
  streamLoading.value = true
  try {
    const data = await getRealtimeSqlStream({ page: page.value, size: size.value })
    sqlStream.value = data?.records || []
    total.value = data?.total || 0
  } catch {
    sqlStream.value = []
    total.value = 0
  } finally {
    streamLoading.value = false
  }
}

async function loadFlowGraph() {
  try {
    const data = await getRealtimeFlowGraph({ limit: 50 })
    flowGraph.value = data || { nodes: [], relations: [], eventCount: 0, analysisCount: 0 }
  } catch {
    flowGraph.value = { nodes: [], relations: [], eventCount: 0, analysisCount: 0 }
  }
}

function formatTime(t) {
  if (!t) return '-'
  const d = new Date(t)
  if (Number.isNaN(d.getTime())) return '-'
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

function truncateSql(sql) {
  if (!sql) return ''
  return sql.length > 80 ? sql.substring(0, 80) + '...' : sql
}
</script>

<style scoped>
.stream-chart-panel {
  width: 100%;
  min-height: 420px;
}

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
