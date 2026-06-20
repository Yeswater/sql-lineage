<template>
  <div class="page-container">
    <!-- 统计 -->
    <div style="display: flex; gap: 16px; margin-bottom: 16px">
      <el-card shadow="never" style="flex: 1">
        <div>
          <span style="color: #909399">待审核</span>
          <span style="margin-left: 8px; font-size: 20px; font-weight: bold; color: #e6a23c">{{ pendingCount }}</span>
        </div>
      </el-card>
      <el-card shadow="never" style="flex: 1">
        <div>
          <span style="color: #909399">已审核</span>
          <span style="margin-left: 8px; font-size: 20px; font-weight: bold; color: #67c23a">{{ appliedCount }}</span>
        </div>
      </el-card>
      <el-card shadow="never" style="flex: 1">
        <div>
          <span style="color: #909399">已忽略</span>
          <span style="margin-left: 8px; font-size: 20px; font-weight: bold; color: #909399">{{ rejectedCount }}</span>
        </div>
      </el-card>
    </div>

    <el-card shadow="never">
      <template #header><strong>CONFLICT 审核列表</strong></template>

      <el-table ref="tableRef" :data="conflicts" border size="small" v-loading="loading" row-key="id">
        <el-table-column type="expand">
          <template #default="{ row }">
            <div style="padding: 12px">
              <div style="margin-bottom: 8px">
                <strong>原始 SQL：</strong>
                <pre style="background: #f5f7fa; padding: 8px; border-radius: 4px; margin-top: 4px; font-size: 12px; white-space: pre-wrap">{{ row.originalSql }}</pre>
              </div>
              <div>
                <el-button size="small" type="primary" :loading="row._analyzing" @click="handleAnalyze(row)">
                  AI 诊断
                </el-button>

                <!-- AI 调用失败：展示上游原始错误 + 手动重试 -->
                <div v-if="row._proposal && isAiCallFailed(row._proposal)" style="margin-top: 12px">
                  <el-alert
                    type="error"
                    :closable="false"
                    show-icon
                    :title="upstreamAlertTitle(row._proposal)"
                  >
                    <p style="margin: 0 0 8px">{{ row._proposal.rootCause }}</p>
                    <el-collapse v-if="row._proposal.upstreamErrorBody">
                      <el-collapse-item title="查看 DeepSeek 原始响应" name="body">
                        <pre class="upstream-error-body">{{ row._proposal.upstreamErrorBody }}</pre>
                      </el-collapse-item>
                    </el-collapse>
                  </el-alert>
                  <div style="margin-top: 12px">
                    <el-button size="small" type="warning" :loading="row._analyzing" @click="handleAnalyze(row)">
                      重试诊断
                    </el-button>
                    <el-button size="small" @click="handleCollapse(row)">收起</el-button>
                  </div>
                </div>

                <!-- AI 诊断成功 -->
                <div
                  v-else-if="row._proposal"
                  style="margin-top: 12px; border: 1px solid #e4e7ed; border-radius: 6px; padding: 12px"
                >
                  <p><strong>AI 根因：</strong>{{ row._proposal.rootCause }}</p>
                  <p><strong>置信度：</strong>{{ row._proposal.confidence }}%</p>
                  <div v-if="row._proposal.proposedRelations && row._proposal.proposedRelations.length > 0" style="margin-top: 8px">
                    <strong>建议新增的关系：</strong>
                    <el-table :data="row._proposal.proposedRelations" size="small" border style="margin-top: 4px">
                      <el-table-column prop="sourceTable" label="源表" />
                      <el-table-column prop="sourceColumn" label="源列" />
                      <el-table-column prop="targetTable" label="目标表" />
                      <el-table-column prop="targetColumn" label="目标列" />
                      <el-table-column prop="relationType" label="类型" width="80" />
                    </el-table>
                  </div>
                  <div style="margin-top: 12px; display: flex; gap: 8px">
                    <el-button size="small" type="success" @click="handleApply(row)">采纳</el-button>
                    <el-button size="small" @click="handleReject(row)">拒绝</el-button>
                    <el-button size="small" @click="handleCollapse(row)">收起</el-button>
                  </div>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="originalSql" label="SQL 摘要" min-width="400">
          <template #default="{ row }">
            <div style="font-family: monospace; font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis">
              {{ truncateSql(row.originalSql) }}
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="摘要" min-width="200" />
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openDiagnose(row)">诊断</el-button>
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
          @current-change="loadConflicts"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { listConflicts, analyzeConflict, applyConflictFix, rejectConflictFix } from '../api/ai'

const conflicts = ref([])
const loading = ref(false)
const page = ref(1)
const size = ref(15)
const total = ref(0)
const tableRef = ref(null)
const sessionApplied = ref(0)
const sessionRejected = ref(0)

const pendingCount = computed(() => Math.max(0, total.value - sessionApplied.value - sessionRejected.value))
const appliedCount = computed(() => sessionApplied.value)
const rejectedCount = computed(() => sessionRejected.value)

onMounted(() => loadConflicts())

async function loadConflicts() {
  loading.value = true
  try {
    const data = await listConflicts({ page: page.value, size: size.value })
    if (data && data.records) {
      conflicts.value = data.records.map(r => ({
        ...r,
        _analyzing: false,
        _proposal: null,
        _fixAction: null
      }))
      total.value = data.total || 0
    }
  } catch {
    ElMessage.error('加载失败')
  } finally {
    loading.value = false
  }
}

function isAiCallFailed(proposal) {
  return proposal.aiCallSuccess === false || proposal.upstreamHttpStatus != null
}

function upstreamAlertTitle(proposal) {
  if (proposal.upstreamHttpStatus) {
    return `DeepSeek 上游异常 HTTP ${proposal.upstreamHttpStatus}`
  }
  return 'AI 诊断失败'
}

function openDiagnose(row) {
  tableRef.value?.toggleRowExpansion(row, true)
  handleAnalyze(row)
}

async function handleAnalyze(row) {
  row._analyzing = true
  try {
    const data = await analyzeConflict(row.id)
    row._proposal = data
    if (isAiCallFailed(data)) {
      ElMessage.warning('AI 诊断失败，请查看上游错误后手动重试')
    } else {
      ElMessage.success('AI 诊断完成')
    }
  } catch (e) {
    ElMessage.error(e.message || '诊断失败')
  } finally {
    row._analyzing = false
  }
}

async function handleApply(row) {
  try {
    await applyConflictFix(row.id)
    ElMessage.success('修复已应用')
    row._fixAction = 'APPLIED'
    row._proposal = null
    tableRef.value?.toggleRowExpansion(row, false)
    sessionApplied.value += 1
    await loadConflicts()
  } catch (e) {
    ElMessage.error(e.message || '应用失败')
  }
}

async function handleReject(row) {
  try {
    await rejectConflictFix(row.id)
    ElMessage.info('已拒绝')
    row._fixAction = 'REJECTED'
    row._proposal = null
    tableRef.value?.toggleRowExpansion(row, false)
    sessionRejected.value += 1
    await loadConflicts()
  } catch (e) {
    ElMessage.error(e.message || '操作失败')
  }
}

function handleCollapse(row) {
  row._proposal = null
  tableRef.value?.toggleRowExpansion(row, false)
}

function truncateSql(sql) {
  if (!sql) return ''
  return sql.length > 80 ? sql.substring(0, 80) + '...' : sql
}
</script>

<style scoped>
.upstream-error-body {
  margin: 0;
  padding: 8px;
  background: #fef0f0;
  border-radius: 4px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
