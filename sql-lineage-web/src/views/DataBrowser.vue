<template>
  <div class="page-container data-browser">
    <!-- 查询条件 -->
    <el-card shadow="never" class="query-card">
      <div class="query-row">
        <div class="query-field">
          <label class="field-label">数据源</label>
          <el-select v-model="store.datasourceId" clearable placeholder="全部" style="width: 200px" @change="onDatasourceChange">
            <el-option v-for="ds in datasources" :key="ds.id" :label="ds.name" :value="ds.id" />
          </el-select>
        </div>
        <div v-if="schemas.length" class="query-field">
          <label class="field-label">Schema</label>
          <el-select v-model="store.schemaName" clearable placeholder="全部" style="width: 160px" @change="onSchemaChange">
            <el-option v-for="s in schemas" :key="s" :label="s" :value="s" />
          </el-select>
        </div>
        <div class="query-field">
          <label class="field-label">表</label>
          <el-select
            v-model="store.tableName"
            filterable
            clearable
            placeholder="选择或输入表名"
            style="width: 280px"
            allow-create
            default-first-option
          >
            <el-option v-for="t in tableOptions" :key="t" :label="t" :value="t" />
          </el-select>
        </div>
        <div class="query-field">
          <label class="field-label">字段</label>
          <el-select
            v-model="store.columnName"
            filterable
            clearable
            placeholder="可选"
            style="width: 180px"
            allow-create
            default-first-option
          >
            <el-option v-for="c in columnOptions" :key="c" :label="c" :value="c" />
          </el-select>
        </div>
        <el-button type="primary" :loading="store.loading" @click="handleAnalyze">
          {{ store.loading ? '分析中...' : '开始分析' }}
        </el-button>
      </div>

      <div class="query-row query-options">
        <div class="query-field">
          <label class="field-label">视图模式</label>
          <el-radio-group v-model="store.direction">
            <el-radio-button value="both">双向</el-radio-button>
            <el-radio-button value="upstream">仅上游</el-radio-button>
            <el-radio-button value="downstream">仅下游</el-radio-button>
          </el-radio-group>
        </div>
        <div class="query-field">
          <label class="field-label">深度</label>
          <el-input-number v-model="store.depth" :min="1" :max="20" size="small" style="width: 120px" />
        </div>
      </div>
    </el-card>

    <!-- 加载中 -->
    <div v-if="store.loading" class="loading-state">
      <el-skeleton :rows="5" animated />
    </div>

    <!-- 错误状态 -->
    <el-alert
      v-else-if="store.error"
      :title="store.error"
      type="error"
      show-icon
      style="margin-top: 16px"
    >
      <template #action>
        <el-button size="small" type="danger" @click="handleAnalyze">重试</el-button>
      </template>
    </el-alert>

    <!-- 空数据 -->
    <el-empty
      v-else-if="store.result && store.totalUpstream === 0 && store.totalDownstream === 0"
      description="未找到血缘关系"
      style="margin-top: 40px"
    >
      <p style="color: var(--el-text-color-secondary); font-size: 13px;">
        建议修改查询方向或增加分析深度
      </p>
    </el-empty>

    <!-- 初始状态 -->
    <el-empty
      v-else-if="!store.result"
      description="选择表名并点击分析，查看上下游血缘关系"
      style="margin-top: 40px"
    />

    <!-- 分析结果 -->
    <template v-if="store.result && (store.totalUpstream > 0 || store.totalDownstream > 0)">
      <!-- 统计卡片 -->
      <div class="stat-cards">
        <div class="stat-group">
          <div class="stat-group-label">上游</div>
          <div class="stat-card">
            <div class="stat-value">{{ store.directUpstream }}</div>
            <div class="stat-label">直接上游</div>
          </div>
          <div class="stat-card">
            <div class="stat-value">{{ store.indirectUpstream }}</div>
            <div class="stat-label">间接上游</div>
          </div>
          <div class="stat-card accent">
            <div class="stat-value">{{ store.totalUpstream }}</div>
            <div class="stat-label">共计上游</div>
          </div>
        </div>
        <div class="stat-group">
          <div class="stat-group-label">下游</div>
          <div class="stat-card">
            <div class="stat-value">{{ store.directDownstream }}</div>
            <div class="stat-label">直接下游</div>
          </div>
          <div class="stat-card">
            <div class="stat-value">{{ store.indirectDownstream }}</div>
            <div class="stat-label">间接下游</div>
          </div>
          <div class="stat-card accent">
            <div class="stat-value">{{ store.totalDownstream }}</div>
            <div class="stat-label">共计下游</div>
          </div>
        </div>
      </div>

      <!-- 列级直接关系 -->
      <el-card v-if="store.columnRelations.length" shadow="never" class="column-relations-card">
        <template #header><strong>列级直接关系（{{ store.tableName }}.{{ store.columnName }}）</strong></template>
        <el-table :data="store.columnRelations" stripe size="small">
          <el-table-column prop="sourceTable" label="源表" min-width="140" />
          <el-table-column prop="sourceColumn" label="源列" width="120" />
          <el-table-column prop="targetTable" label="目标表" min-width="140" />
          <el-table-column prop="targetColumn" label="目标列" width="120" />
          <el-table-column prop="relationType" label="关系类型" width="100" />
        </el-table>
      </el-card>

      <!-- 上下游表格 -->
      <el-card shadow="never" class="result-table-card">
        <el-table :data="filteredResults" stripe style="width: 100%" @sort-change="handleSortChange">
          <el-table-column label="方向" width="100" prop="directionText" sortable="custom">
            <template #default="{ row }">
              <span :class="row.direction === 'upstream' ? 'dir-up' : 'dir-down'">
                {{ row.directionText }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="表名" prop="tableName" min-width="200" sortable="custom" />
          <el-table-column label="距离" width="80" prop="depth" sortable="custom" />
          <el-table-column label="关系类型" width="140" prop="relationType" sortable="custom" />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button text size="small" @click="goToDetail(row.tableName)">详情</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </template>
  </div>
</template>

<script setup>
import { computed, ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useLineageBrowseStore } from '../stores/lineageBrowse'
import { listDatasources, listDatasourceSchemas, listDatasourceTables, listDatasourceColumns } from '../api/datasource'

const router = useRouter()
const route = useRoute()
const store = useLineageBrowseStore()
const sortKey = ref('')
const sortOrder = ref('')
const datasources = ref([])
const schemas = ref([])
const tableOptions = ref([])
const columnOptions = ref([])

const filteredResults = computed(() => {
  const upstream = (store.result?.upstream || []).map(t => ({
    ...t,
    direction: 'upstream',
    directionText: '▲ 上游'
  }))
  const downstream = (store.result?.downstream || []).map(t => ({
    ...t,
    direction: 'downstream',
    directionText: '▼ 下游'
  }))

  let all = [...upstream, ...downstream]

  // 按视图模式过滤
  if (store.direction === 'upstream') {
    all = upstream
  } else if (store.direction === 'downstream') {
    all = downstream
  }

  // 排序
  if (sortKey.value) {
    all.sort((a, b) => {
      const va = a[sortKey.value]
      const vb = b[sortKey.value]
      if (typeof va === 'string') return sortOrder.value === 'ascending' ? va.localeCompare(vb) : vb.localeCompare(va)
      return sortOrder.value === 'ascending' ? (va - vb) : (vb - va)
    })
  }

  return all
})

async function loadDatasources() {
  try {
    datasources.value = await listDatasources() || []
  } catch {
    datasources.value = []
  }
}

async function onDatasourceChange() {
  store.schemaName = ''
  store.tableName = ''
  store.columnName = ''
  schemas.value = []
  tableOptions.value = []
  columnOptions.value = []
  if (!store.datasourceId) return
  try {
    schemas.value = await listDatasourceSchemas(store.datasourceId) || []
    tableOptions.value = await listDatasourceTables(store.datasourceId) || []
  } catch {
    schemas.value = []
    tableOptions.value = []
  }
}

async function onSchemaChange() {
  store.tableName = ''
  store.columnName = ''
  columnOptions.value = []
  if (!store.datasourceId) return
  try {
    tableOptions.value = await listDatasourceTables(store.datasourceId, store.schemaName || undefined) || []
  } catch {
    tableOptions.value = []
  }
}

watch(() => store.tableName, async (table) => {
  columnOptions.value = []
  if (!store.datasourceId || !table) return
  try {
    columnOptions.value = await listDatasourceColumns(store.datasourceId, table, store.schemaName || undefined) || []
  } catch {
    columnOptions.value = []
  }
})

watch(() => route.query, (q) => {
  if (q.table) store.tableName = String(q.table)
  if (q.column) store.columnName = String(q.column)
  if (q.table && !store.result) store.fetchLineage()
}, { immediate: true })

onMounted(loadDatasources)

function handleAnalyze() {
  store.fetchLineage()
}

function handleSortChange({ prop, order }) {
  sortKey.value = prop || ''
  sortOrder.value = order || ''
}

function goToDetail(tableName) {
  router.push({ path: '/lineage', query: { search: tableName } })
}
</script>

<style scoped>
.query-card {
  margin-bottom: 16px;
}

.query-row {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 12px;
}

.query-row:last-child {
  margin-bottom: 0;
}

.query-options {
  padding-top: 8px;
  border-top: 1px solid var(--el-border-color-light, #ebeef5);
}

.query-field {
  display: flex;
  align-items: center;
  gap: 8px;
}

.field-label {
  font-size: 13px;
  color: var(--el-text-color-secondary, #606266);
  white-space: nowrap;
  min-width: 60px;
}

.loading-state {
  margin-top: 24px;
}

.stat-cards {
  display: flex;
  gap: 24px;
  margin-bottom: 16px;
}

.stat-group {
  flex: 1;
  display: flex;
  gap: 12px;
  align-items: center;
}

.stat-group-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary, #606266);
  min-width: 32px;
}

.stat-card {
  flex: 1;
  text-align: center;
  padding: 12px 8px;
  background: var(--el-color-primary-light-9, #ecf5ff);
  border-radius: 8px;
  transition: transform 0.2s;
}

.stat-card:hover {
  transform: translateY(-2px);
}

.stat-card.accent {
  background: var(--el-color-primary, #409eff);
  color: #fff;
}

.stat-value {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
}

.stat-label {
  font-size: 12px;
  margin-top: 4px;
  color: inherit;
  opacity: 0.8;
}

.result-table-card {
  margin-top: 16px;
}

.column-relations-card {
  margin-bottom: 16px;
}

.dir-up {
  color: var(--el-color-success, #67c23a);
  font-weight: 600;
}

.dir-down {
  color: var(--el-color-primary, #409eff);
  font-weight: 600;
}
</style>
