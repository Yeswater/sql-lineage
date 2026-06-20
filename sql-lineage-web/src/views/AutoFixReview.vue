<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <strong>CONFLICT 审核列表</strong>
        <el-select v-model="fixActionFilter" style="width: 140px" @change="loadConflicts">
          <el-option label="全部" value="ALL" />
          <el-option label="待审核" value="PENDING" />
          <el-option label="已采纳" value="APPLIED" />
          <el-option label="已忽略" value="REJECTED" />
        </el-select>
      </div>
    </template>

    <TableScrollWrap v-slot="{ tableHeight }">
      <el-table
        ref="tableRef"
        :data="conflicts"
        border
        size="small"
        v-loading="loading"
        row-key="id"
        :height="tableHeight"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <div style="padding: 12px">
              <div style="margin-bottom: 8px">
                <strong>原始 SQL：</strong>
                <pre class="sql-preview">{{ row.originalSql }}</pre>
              </div>

              <div class="conflict-detail-block">
                <div class="conflict-stats">
                  <el-tag size="small" type="info">解析器关系 {{ row.parserRelationCount ?? 0 }}</el-tag>
                  <el-tag size="small" type="warning">AI 关系 {{ row.aiRelationCount ?? 0 }}</el-tag>
                  <el-tag size="small" type="danger">冲突 {{ (row.conflictDetails || []).length }} 处</el-tag>
                </div>
                <ul v-if="row.conflictDetails && row.conflictDetails.length" class="conflict-list">
                  <li v-for="(item, idx) in row.conflictDetails" :key="idx">{{ item }}</li>
                </ul>
                <p v-else class="conflict-empty">{{ row.conflictSummary }}</p>
              </div>

              <div class="action-row">
                <el-button size="small" type="primary" :loading="row._analyzing" @click="handleAnalyze(row)">
                  AI 诊断
                </el-button>
                <el-button size="small" @click="openManualDialog(row)">人工诊断</el-button>
              </div>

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

              <div v-else-if="row._proposal" class="proposal-panel">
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
                <div class="proposal-actions">
                  <el-button size="small" type="success" @click="handleApply(row)">采纳</el-button>
                  <el-button size="small" @click="handleReject(row)">拒绝</el-button>
                  <el-button size="small" @click="handleCollapse(row)">收起</el-button>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="originalSql" label="SQL 摘要" min-width="180">
          <template #default="{ row }">
            <SqlPreviewCell :sql="row.originalSql" :max-len="48" />
          </template>
        </el-table-column>
        <el-table-column prop="conflictSummary" label="冲突信息" min-width="220" show-overflow-tooltip />
        <el-table-column prop="fixAction" label="审核状态" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="fixActionTag(row.fixAction)">{{ fixActionLabel(row.fixAction) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="摘要" min-width="140" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="openDiagnose(row)">AI 诊断</el-button>
            <el-button size="small" link @click="openManualFromRow(row)">人工</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <el-dialog v-model="manualDialogVisible" title="人工诊断" width="480px" destroy-on-close>
      <p class="manual-hint">选择以哪一侧结果为准，或忽略本次冲突（不修改血缘关系）。</p>
      <el-radio-group v-model="manualResolution" class="manual-radio">
        <el-radio value="PARSER">采纳解析器结果</el-radio>
        <el-radio value="AI">采纳 AI 结果</el-radio>
        <el-radio value="REJECT">忽略冲突</el-radio>
      </el-radio-group>
      <el-input
        v-model="manualComment"
        type="textarea"
        :rows="3"
        placeholder="备注（可选）"
        style="margin-top: 12px"
      />
      <template #footer>
        <el-button @click="manualDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="manualSubmitting" @click="submitManualResolve">确认</el-button>
      </template>
    </el-dialog>

    <template #footer>
      <AppPagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        @change="loadConflicts"
      />
    </template>
  </PageShell>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  listConflicts,
  analyzeConflict,
  applyConflictFix,
  rejectConflictFix,
  manualResolveConflict
} from '../api/ai'
import SqlPreviewCell from '../components/common/SqlPreviewCell.vue'
import AppPagination from '../components/common/AppPagination.vue'
import PageShell from '../components/layout/PageShell.vue'
import TableScrollWrap from '../components/layout/TableScrollWrap.vue'
import { formatTime } from '../shared/utils'

const conflicts = ref([])
const loading = ref(false)
const page = ref(1)
const size = ref(15)
const total = ref(0)
const tableRef = ref(null)
const fixActionFilter = ref('ALL')

const manualDialogVisible = ref(false)
const manualResolution = ref('PARSER')
const manualComment = ref('')
const manualSubmitting = ref(false)
const manualTargetRow = ref(null)

onMounted(() => loadConflicts())

async function loadConflicts() {
  loading.value = true
  try {
    const data = await listConflicts({ page: page.value, size: size.value, fixAction: fixActionFilter.value })
    if (data && data.records) {
      conflicts.value = data.records.map(r => ({
        ...r,
        _analyzing: false,
        _proposal: null
      }))
      total.value = data.total || 0
    }
  } catch {
    ElMessage.error('加载失败')
  } finally {
    loading.value = false
  }
}

function fixActionLabel(action) {
  return { PENDING: '待审核', APPLIED: '已采纳', REJECTED: '已忽略' }[action] || action || '待审核'
}
function fixActionTag(action) {
  return { PENDING: 'warning', APPLIED: 'success', REJECTED: 'info' }[action] || 'warning'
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

function openManualDialog(row) {
  manualTargetRow.value = row
  manualResolution.value = 'PARSER'
  manualComment.value = ''
  manualDialogVisible.value = true
}

function openManualFromRow(row) {
  tableRef.value?.toggleRowExpansion(row, true)
  openManualDialog(row)
}

async function submitManualResolve() {
  if (!manualTargetRow.value) return
  manualSubmitting.value = true
  try {
    await manualResolveConflict(manualTargetRow.value.id, {
      resolution: manualResolution.value,
      comment: manualComment.value || undefined
    })
    ElMessage.success('人工诊断已提交')
    manualDialogVisible.value = false
    tableRef.value?.toggleRowExpansion(manualTargetRow.value, false)
    await loadConflicts()
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  } finally {
    manualSubmitting.value = false
  }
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
    row._proposal = null
    tableRef.value?.toggleRowExpansion(row, false)
    await loadConflicts()
  } catch (e) {
    ElMessage.error(e.message || '应用失败')
  }
}

async function handleReject(row) {
  try {
    await rejectConflictFix(row.id)
    ElMessage.info('已拒绝')
    row._proposal = null
    tableRef.value?.toggleRowExpansion(row, false)
    await loadConflicts()
  } catch (e) {
    ElMessage.error(e.message || '操作失败')
  }
}

function handleCollapse(row) {
  row._proposal = null
  tableRef.value?.toggleRowExpansion(row, false)
}
</script>

<style scoped>
.header-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sql-preview {
  background: #f5f7fa;
  padding: 8px;
  border-radius: 4px;
  margin-top: 4px;
  font-size: 12px;
  white-space: pre-wrap;
}

.conflict-detail-block {
  margin-bottom: 12px;
  padding: 10px;
  border: 1px solid #fde2e2;
  border-radius: 6px;
  background: #fef0f0;
}

.conflict-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}

.conflict-list {
  margin: 0;
  padding-left: 18px;
  font-size: 12px;
  line-height: 1.6;
}

.conflict-empty {
  margin: 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.action-row {
  display: flex;
  gap: 8px;
}

.manual-hint {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.manual-radio {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}

.upstream-error-body {
  margin: 0;
  padding: 8px;
  background: #fef0f0;
  border-radius: 4px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}

.proposal-panel {
  margin-top: 12px;
  border: 1px solid #e4e7ed;
  border-radius: 6px;
  padding: 12px;
}

.proposal-actions {
  margin-top: 12px;
  display: flex;
  gap: 8px;
}
</style>
