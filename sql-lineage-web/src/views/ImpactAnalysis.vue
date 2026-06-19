<template>
  <!--
    @deprecated 影响分析页面已合并到 DataBrowser.vue（血缘浏览页）
    请使用 /data-browser 路由替代 /impact
    该文件仅为向后兼容保留，后续版本将移除
  -->
  <div class="impact-analysis">
    <div class="page-header">
      <h2>影响分析</h2>
      <p class="page-desc">选择数据表，分析其变更将影响哪些下游对象</p>
    </div>

    <el-card shadow="never" class="query-card">
      <el-form :inline="true" :model="queryForm" label-width="80px">
        <el-form-item label="表名">
          <el-select
            v-model="queryForm.tableName"
            filterable
            allow-create
            clearable
            placeholder="输入或选择表名"
            style="width: 320px"
          >
            <el-option
              v-for="t in presetTables"
              :key="t"
              :label="t"
              :value="t"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="分析深度">
          <el-input-number v-model="queryForm.depth" :min="1" :max="20" style="width: 120px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="doAnalyze" :loading="loading" :disabled="!queryForm.tableName">
            <el-icon><Search /></el-icon>
            确认分析
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-row :gutter="16" class="stat-row" v-if="result">
      <el-col :span="8">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">直接下游</div>
          <div class="stat-value primary">{{ result.directDownstream?.length ?? 0 }}</div>
          <div class="stat-desc">直接影响的对象数</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">间接下游</div>
          <div class="stat-value warning">{{ result.indirectDownstream?.length ?? 0 }}</div>
          <div class="stat-desc">通过链路间接影响的对象数</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">共计影响</div>
          <div class="stat-value success">{{ result.totalAffectedN ?? 0 }}</div>
          <div class="stat-desc">受影响的总表数</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="result-card">
      <template #header>
        <span>受影响对象列表（共 {{ result?.totalAffectedN ?? 0 }} 个）</span>
      </template>

      <div v-if="loading" class="empty-state">
        <el-skeleton :rows="5" animated />
      </div>

      <div v-else-if="!result" class="empty-state">
        <el-empty description="请选择表名进行分析" />
      </div>

      <div v-else-if="result && result.totalAffectedN === 0" class="empty-state">
        <el-empty description="未发现受影响的下游对象" />
      </div>

      <el-table
        v-else
        :data="flattenItems"
        stripe
        border
        style="width: 100%"
        v-loading="loading"
      >
        <el-table-column prop="tableName" label="表名" min-width="220" show-overflow-tooltip />
        <el-table-column prop="depth" label="距离" width="100" align="center" />
        <el-table-column prop="relationType" label="关系类型" width="140" align="center">
          <template #default="{ row }">
            <el-tag :type="getRelationTagType(row.relationType)" size="small">
              {{ row.relationType || '依赖' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="depth" label="层级" width="100" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.depth === 1" type="primary" size="small">直接</el-tag>
            <el-tag v-else type="warning" size="small">间接</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { analyzeImpact } from '../api/lineage.js'

const presetTables = [
  'ods.orders', 'ods.payment', 'ods.refund', 'ods.logistics',
  'ods.users', 'ods.products', 'ods.shops', 'ods.categories',
  'ods.invoices', 'ods.fees', 'ods.settlements',
  'dwd.fact_order', 'dwd.fact_payment', 'dwd.fact_refund',
  'dwd.fact_logistics', 'dwd.fact_accounting', 'dwd.dim_user', 'dwd.dim_product',
  'dws.ws_order_daily', 'dws.ws_product_daily', 'dws.ws_shop_daily',
  'dws.ws_user_daily', 'dws.ws_finance_daily', 'dws.ws_finance_monthly',
  'ads.rpt_trade_analysis', 'ads.rpt_product_analysis',
  'ads.rpt_finance_report', 'ads.rpt_profit_analysis'
]

const queryForm = reactive({
  tableName: '',
  depth: 10
})

const result = ref(null)
const loading = ref(false)

const flattenItems = computed(() => {
  if (!result.value) return []
  const direct = (result.value.directDownstream || []).map(d => ({ ...d, _type: 'direct' }))
  const indirect = (result.value.indirectDownstream || []).map(d => ({ ...d, _type: 'indirect' }))
  return [...direct, ...indirect]
})

async function doAnalyze() {
  if (!queryForm.tableName) return
  loading.value = true
  result.value = null
  try {
    const res = await analyzeImpact(queryForm.tableName, queryForm.depth)
    result.value = res.data
  } catch (e) {
    result.value = null
  } finally {
    loading.value = false
  }
}

function getRelationTagType(relationType) {
  if (!relationType) return 'info'
  const map = {
    'INSERT_SELECT': 'primary',
    'CREATE_AS': 'success',
    'SELECT': '',
    'UPDATE': 'warning',
    'DELETE': 'danger'
  }
  return map[relationType] || ''
}
</script>

<style scoped>
.impact-analysis { padding: 24px; }
.page-header { margin-bottom: 20px; }
.page-header h2 { margin: 0 0 6px 0; font-size: 22px; color: #303133; }
.page-desc { margin: 0; font-size: 14px; color: #909399; }
.query-card { margin-bottom: 16px; }
.stat-row { margin-bottom: 16px; }
.stat-card { text-align: center; }
.stat-label { font-size: 14px; color: #909399; margin-bottom: 8px; }
.stat-value { font-size: 32px; font-weight: 700; margin-bottom: 4px; }
.stat-value.primary { color: #409eff; }
.stat-value.warning { color: #e6a23c; }
.stat-value.success { color: #67c23a; }
.stat-desc { font-size: 12px; color: #c0c4cc; }
.result-card { min-height: 200px; }
.empty-state { padding: 60px 0; display: flex; justify-content: center; }
</style>
