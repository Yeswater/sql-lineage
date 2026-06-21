<template>
  <div class="conflict-review-expand" :class="{ 'conflict-review-expand--inline': inline }">
    <div style="margin-bottom: 8px">
      <strong>原始 SQL：</strong>
      <pre class="sql-preview">{{ row.originalSql }}</pre>
    </div>

    <div class="conflict-detail-block">
      <div class="conflict-stats">
        <el-tag size="small" type="info">解析器关系 {{ row.parserRelationCount ?? 0 }}</el-tag>
        <el-tag size="small" type="warning">AI 关系 {{ row.aiRelationCount ?? 0 }}</el-tag>
        <el-tag size="small" type="danger">冲突 {{ (row.conflictDetails || []).length }} 处</el-tag>
        <el-tag size="small" :type="fixActionTag(row.fixAction)">审核：{{ fixActionLabel(row.fixAction) }}</el-tag>
      </div>
      <ul v-if="row.conflictDetails && row.conflictDetails.length" class="conflict-list">
        <li v-for="(item, idx) in row.conflictDetails" :key="idx">{{ item }}</li>
      </ul>
      <p v-else class="conflict-empty">{{ row.conflictSummary }}</p>
    </div>

    <div class="action-row">
      <el-button size="small" type="primary" :loading="row._analyzing" @click="handleAnalyze">
        AI 诊断
      </el-button>
      <el-button size="small" @click="openManualDialog" v-if="!hideManualResolve">人工诊断</el-button>
      <span v-if="inline" class="inline-hint">审核结果可多次修改</span>
    </div>

    <div v-if="row._proposal && isAiCallFailed(row._proposal)" style="margin-top: 12px">
      <el-alert type="error" :closable="false" show-icon :title="upstreamAlertTitle(row._proposal)">
        <p style="margin: 0 0 8px">{{ row._proposal.rootCause }}</p>
        <el-collapse v-if="row._proposal.upstreamErrorBody">
          <el-collapse-item title="查看 DeepSeek 原始响应" name="body">
            <pre class="upstream-error-body">{{ row._proposal.upstreamErrorBody }}</pre>
          </el-collapse-item>
        </el-collapse>
      </el-alert>
      <div style="margin-top: 12px">
        <el-button size="small" type="warning" :loading="row._analyzing" @click="handleAnalyze">重试诊断</el-button>
        <el-button v-if="!inline" size="small" @click="clearProposal">收起</el-button>
      </div>
    </div>

    <div v-else-if="row._proposal" class="proposal-panel">
      <p><strong>AI 根因：</strong>{{ row._proposal.rootCause }}</p>
      <p><strong>置信度：</strong>{{ row._proposal.confidence }}%</p>
      <div v-if="row._proposal.proposedRelations?.length" style="margin-top: 8px">
        <strong>建议新增的关系：</strong>
        <el-table :data="row._proposal.proposedRelations" size="small" stripe style="margin-top: 4px">
          <el-table-column prop="sourceTable" label="源表" :min-width="LINEAGE_REL_COL.sourceTable" show-overflow-tooltip />
          <el-table-column prop="sourceColumn" label="源列" :min-width="LINEAGE_REL_COL.sourceColumn" show-overflow-tooltip />
          <el-table-column prop="targetTable" label="目标表" :min-width="LINEAGE_REL_COL.targetTable" show-overflow-tooltip />
          <el-table-column prop="targetColumn" label="目标列" :min-width="LINEAGE_REL_COL.targetColumn" show-overflow-tooltip />
          <el-table-column prop="relationType" label="类型" :width="LINEAGE_REL_COL.relationType" />
        </el-table>
      </div>
      <div class="proposal-actions">
        <el-button size="small" type="success" @click="handleApply">采纳</el-button>
        <el-button size="small" @click="handleReject">拒绝</el-button>
        <el-button v-if="!inline" size="small" @click="clearProposal">收起</el-button>
      </div>
    </div>

    <el-dialog v-if="!hideManualResolve" v-model="manualDialogVisible" title="人工诊断" width="480px" destroy-on-close append-to-body>
      <p class="manual-hint">选择以哪一侧结果为准，或忽略本次冲突。可多次修改审核结果。</p>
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
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  analyzeConflict,
  applyConflictFix,
  rejectConflictFix,
  manualResolveConflict
} from '../../api/ai'
import { LINEAGE_REL_COL } from '../../shared/tableColumns'

const props = defineProps({
  row: { type: Object, required: true },
  inline: { type: Boolean, default: false },
  /** 详情页内联场景：底栏固定采纳，隐藏人工诊断 Dialog */
  hideManualResolve: { type: Boolean, default: false }
})

const emit = defineEmits(['refresh'])

const manualDialogVisible = ref(false)
const manualResolution = ref('PARSER')
const manualComment = ref('')
const manualSubmitting = ref(false)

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

function openManualDialog() {
  manualResolution.value = 'PARSER'
  manualComment.value = ''
  manualDialogVisible.value = true
}

async function submitManualResolve() {
  manualSubmitting.value = true
  try {
    await manualResolveConflict(props.row.id, {
      resolution: manualResolution.value,
      comment: manualComment.value || undefined
    })
    ElMessage.success('人工诊断已提交')
    manualDialogVisible.value = false
    props.row._proposal = null
    emit('refresh')
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  } finally {
    manualSubmitting.value = false
  }
}

async function handleAnalyze() {
  props.row._analyzing = true
  try {
    const data = await analyzeConflict(props.row.id)
    props.row._proposal = data
    if (isAiCallFailed(data)) {
      ElMessage.warning('AI 诊断失败，请查看上游错误后手动重试')
    } else {
      ElMessage.success('AI 诊断完成')
    }
  } catch (e) {
    ElMessage.error(e.message || '诊断失败')
  } finally {
    props.row._analyzing = false
  }
}

async function handleApply() {
  try {
    await applyConflictFix(props.row.id)
    ElMessage.success('修复已应用')
    props.row._proposal = null
    emit('refresh')
  } catch (e) {
    ElMessage.error(e.message || '应用失败')
  }
}

async function handleReject() {
  try {
    await rejectConflictFix(props.row.id)
    ElMessage.info('已拒绝')
    props.row._proposal = null
    emit('refresh')
  } catch (e) {
    ElMessage.error(e.message || '操作失败')
  }
}

function clearProposal() {
  props.row._proposal = null
}
</script>

<style scoped>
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
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.inline-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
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

.conflict-review-expand--inline {
  padding: 8px 0;
}
</style>
