<template>
  <PageShell layout="fill">
    <div class="audit-detail" v-loading="loading">
      <HorizontalSplitPane
        class="audit-split"
        :default-ratio="0.48"
        :min-left="320"
        :min-right="360"
        storage-key="lineage-audit-split"
      >
        <template #left>
          <div class="audit-left">
            <SqlCodeMirror
              :sql="reviewRecord?.originalSql || ''"
              :dialect="sqlDialect"
              title="原始 SQL"
            />
          </div>
        </template>

        <template #right>
          <HorizontalSplitPane
            class="audit-inner-split"
            :default-ratio="0.72"
            :min-left="280"
            :min-right="240"
            storage-key="lineage-audit-copilot-split"
          >
            <template #left>
              <div class="audit-right">
                <div class="audit-toolbar">
                  <div class="audit-toolbar__meta">
                    <el-tag size="small" type="danger">冲突 {{ conflictCount }} 处</el-tag>
                    <el-tag v-if="reviewRecord?.fixAction" size="small" :type="fixActionTag(reviewRecord.fixAction)">
                      {{ fixActionLabel(reviewRecord.fixAction) }}
                    </el-tag>
                  </div>
                  <el-button type="primary" @click="openManualDialog">人工审核</el-button>
                </div>

                <VerticalSplitPane
                  class="audit-compare-split"
                  :default-ratio="0.5"
                  :min-top="140"
                  :min-bottom="140"
                  storage-key="lineage-audit-compare-split"
                >
                  <template #top>
                    <ConflictSideResultPanel
                      title="解析引擎结果"
                      :summary="reviewRecord?.parserSummary"
                      :relations="reviewRecord?.parserRelations || []"
                    />
                  </template>
                  <template #bottom>
                    <ConflictSideResultPanel
                      title="AI 分析结果"
                      :summary="reviewRecord?.aiSummary"
                      :relations="reviewRecord?.aiRelations || []"
                    />
                  </template>
                </VerticalSplitPane>
              </div>
            </template>
            <template #right>
              <AuditCopilotPanel :analysis-id="route.params.id" />
            </template>
          </HorizontalSplitPane>
        </template>
      </HorizontalSplitPane>
    </div>

    <el-dialog v-model="manualDialogVisible" title="人工审核" width="480px" destroy-on-close append-to-body>
      <p class="manual-hint">选择以哪一侧结果为准。审核完成后将进入血缘详情，结果可多次修改。</p>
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
        <el-button type="primary" :loading="manualSubmitting" @click="submitManualResolve">确认并完成审核</el-button>
      </template>
    </el-dialog>
  </PageShell>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageShell from '../components/layout/PageShell.vue'
import HorizontalSplitPane from '../components/layout/HorizontalSplitPane.vue'
import VerticalSplitPane from '../components/layout/VerticalSplitPane.vue'
import SqlCodeMirror from '../components/common/SqlCodeMirror.vue'
import ConflictSideResultPanel from '../components/lineage/ConflictSideResultPanel.vue'
import AuditCopilotPanel from '../components/lineage/AuditCopilotPanel.vue'
import { getAnalysisDetail } from '../api/lineage'
import { manualResolveConflict } from '../api/ai'

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const reviewRecord = ref(null)
const sqlDialect = ref('postgresql')

const manualDialogVisible = ref(false)
const manualResolution = ref('PARSER')
const manualComment = ref('')
const manualSubmitting = ref(false)

const conflictCount = computed(() => reviewRecord.value?.conflictDetails?.length || 0)

function fixActionLabel(action) {
  return { PENDING: '待审核', APPLIED: '已采纳', REJECTED: '已忽略' }[action] || action || '待审核'
}
function fixActionTag(action) {
  return { PENDING: 'warning', APPLIED: 'success', REJECTED: 'info' }[action] || 'warning'
}

async function loadDetail() {
  loading.value = true
  try {
    const res = await getAnalysisDetail(route.params.id)
    reviewRecord.value = res?.conflictReview || null
    if (reviewRecord.value) {
      reviewRecord.value.originalSql = reviewRecord.value.originalSql || res?.analysis?.originalSql
    } else if (res?.analysis) {
      reviewRecord.value = {
        id: res.analysis.id,
        originalSql: res.analysis.originalSql,
        fixAction: 'PENDING',
        conflictDetails: [],
        conflictSummary: '暂无冲突明细',
        parserRelations: [],
        aiRelations: []
      }
    }
    const mode = res?.analysis?.analyzeMode || ''
    sqlDialect.value = mode.includes('MYSQL') ? 'mysql' : 'postgresql'
  } catch {
    ElMessage.error('加载审核详情失败')
  } finally {
    loading.value = false
  }
}

function openManualDialog() {
  manualResolution.value = 'PARSER'
  manualComment.value = ''
  manualDialogVisible.value = true
}

function goLineageDetail() {
  router.replace(`/lineage/${route.params.id}`)
}

async function submitManualResolve() {
  manualSubmitting.value = true
  try {
    await manualResolveConflict(route.params.id, {
      resolution: manualResolution.value,
      comment: manualComment.value || undefined
    })
    ElMessage.success('审核已完成')
    manualDialogVisible.value = false
    goLineageDetail()
  } catch (e) {
    ElMessage.error(e.message || '提交失败')
  } finally {
    manualSubmitting.value = false
  }
}

onMounted(loadDetail)
</script>

<style scoped>
.audit-detail {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.audit-split {
  flex: 1;
  min-height: 0;
}

.audit-left,
.audit-right {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.audit-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
  flex-shrink: 0;
}

.audit-toolbar__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.audit-compare-split {
  flex: 1;
  min-height: 0;
}

.audit-inner-split {
  height: 100%;
  min-height: 0;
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
</style>
