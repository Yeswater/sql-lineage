<template>
  <PageShell layout="fill">
    <template #header>
      <div class="status-cards">
        <el-card shadow="never" class="status-card">
          <div class="status-card__inner">
            <span class="status-dot" :class="{ up: connected }" />
            <span>RocketMQ</span>
            <el-tag :type="connected ? 'success' : 'info'" size="small">
              {{ connected ? '管道活跃' : (mqOnline ? '待消费' : '未连接') }}
            </el-tag>
          </div>
        </el-card>
        <el-card shadow="never" class="status-card">
          <div>
            <span class="status-label">平均延迟</span>
            <span class="status-value">{{ latency }}</span>
          </div>
        </el-card>
        <el-card shadow="never" class="status-card">
          <div>
            <span class="status-label">今日已处理</span>
            <span class="status-value">{{ todayProcessed }}</span>
            <span class="status-unit">条 SQL</span>
          </div>
        </el-card>
      </div>
    </template>

    <div class="realtime-body">
      <section class="realtime-table-section">
        <div class="section-title"><strong>实时 SQL 流</strong></div>
        <TableScrollWrap v-slot="{ tableHeight }">
          <el-table
            :data="sqlStream"
            border
            size="small"
            style="width: 100%"
            v-loading="streamLoading"
            :height="tableHeight"
          >
            <el-table-column label="时间" width="150">
              <template #default="{ row }">
                {{ formatTime(row.captureTime) }}
              </template>
            </el-table-column>
            <el-table-column prop="source" label="来源" width="140" />
            <el-table-column label="SQL 摘要" min-width="400">
              <template #default="{ row }">
                <div class="sql-snippet">{{ truncateSql(row.sqlText) }}</div>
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
        </TableScrollWrap>
        <div class="table-pagination">
          <el-pagination
            v-model:current-page="page"
            v-model:page-size="size"
            :total="total"
            layout="prev, pager, next"
            small
            @current-change="loadSqlStream"
          />
        </div>
      </section>

      <section class="realtime-graph-section">
        <div class="section-title section-title--row">
          <strong>实时数据流图</strong>
          <span class="graph-meta">
            基于最近 {{ flowGraph.eventCount || 0 }} 条 SQL · {{ flowGraph.analysisCount || 0 }} 次分析
          </span>
        </div>
        <div v-if="flowGraph.nodes?.length" class="stream-chart-panel">
          <LineageGraphG6
            :nodes="flowGraphNodes"
            :relations="flowGraphRelations"
            :height="graphHeight"
          />
        </div>
        <div v-else class="stream-chart-placeholder">
          <div style="text-align: center">
            <el-icon :size="48"><Connection /></el-icon>
            <p style="margin-top: 8px">等待 RocketMQ 实时 SQL 数据…</p>
            <p class="chart-hint">消费并分析后将自动聚合表节点与字段关系</p>
          </div>
        </div>
      </section>
    </div>
  </PageShell>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { Connection } from '@element-plus/icons-vue'
import LineageGraphG6 from '../components/lineage/LineageGraphG6.vue'
import PageShell from '../components/layout/PageShell.vue'
import TableScrollWrap from '../components/layout/TableScrollWrap.vue'
import { getRealtimeStats, getRealtimeSqlStream, getRealtimeFlowGraph } from '../api/ai'
import { formatTime } from '../shared/utils'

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
const graphHeight = ref(280)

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

function truncateSql(sql) {
  if (!sql) return ''
  return sql.length > 80 ? sql.substring(0, 80) + '...' : sql
}
</script>

<style scoped>
.status-cards {
  display: flex;
  gap: 16px;
}

.status-card {
  flex: 1;
}

.status-card__inner {
  display: flex;
  align-items: center;
  gap: 8px;
}

.status-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #bbb;
  display: inline-block;
}

.status-dot.up {
  background: #67c23a;
}

.status-label {
  color: #909399;
}

.status-value {
  margin-left: 8px;
  font-size: 18px;
  font-weight: bold;
  color: #303133;
}

.status-unit {
  margin-left: 4px;
  color: #909399;
}

.realtime-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
  overflow: hidden;
}

.realtime-table-section {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.realtime-graph-section {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.section-title {
  flex-shrink: 0;
  margin-bottom: 8px;
}

.section-title--row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.graph-meta {
  font-size: 12px;
  color: #909399;
}

.realtime-table-section :deep(.table-scroll-wrap) {
  flex: 1;
  min-height: 0;
}

.table-pagination {
  flex-shrink: 0;
  text-align: center;
  padding-top: 12px;
}

.sql-snippet {
  font-family: monospace;
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stream-chart-panel {
  flex: 1;
  min-height: 0;
}

.stream-chart-placeholder {
  flex: 1;
  min-height: 200px;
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
