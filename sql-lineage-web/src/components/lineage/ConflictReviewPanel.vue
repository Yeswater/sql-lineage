<template>
  <!-- 列表模式：完整审核表格 -->
  <template v-if="mode === 'list'">
    <div class="review-list-header">
      <el-select v-model="fixActionFilter" style="width: 140px" @change="loadConflicts">
        <el-option label="全部" value="ALL" />
        <el-option label="待审核" value="PENDING" />
        <el-option label="已采纳" value="APPLIED" />
        <el-option label="已忽略" value="REJECTED" />
      </el-select>
    </div>

    <TableScrollWrap v-slot="{ tableHeight }">
      <el-table
        ref="tableRef"
        :data="conflicts"
        size="small"
        v-loading="loading"
        row-key="id"
        :height="tableHeight"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <ConflictReviewExpand :row="row" @refresh="loadConflicts" />
          </template>
        </el-table-column>
        <el-table-column prop="originalSql" label="SQL 摘要" min-width="180">
          <template #default="{ row }">
            <SqlPreviewCell :sql="row.originalSql" :max-len="48" />
          </template>
        </el-table-column>
        <el-table-column prop="conflictSummary" label="冲突信息" min-width="160" show-overflow-tooltip />
        <el-table-column prop="fixAction" label="审核状态" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="fixActionTag(row.fixAction)">{{ fixActionLabel(row.fixAction) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="摘要" min-width="120" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button
              size="small"
              type="primary"
              link
              :disabled="!canViewLineage(row)"
              @click="goDetail(row.id)"
            >
              查看血缘
            </el-button>
            <el-button size="small" type="primary" link @click="openDiagnose(row)">AI 诊断</el-button>
            <el-button size="small" link @click="openManualFromRow(row)">人工</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <AppPagination
      v-model:current-page="page"
      v-model:page-size="size"
      :total="total"
      @change="loadConflicts"
    />
  </template>

  <!-- 内联模式：详情页单条审核 -->
  <div v-else-if="inlineRecord" class="inline-review">
    <el-alert
      v-if="reviewBlocked"
      type="warning"
      show-icon
      :closable="false"
      title="存在解析冲突，请先完成审核后再查看血缘图谱"
      style="margin-bottom: 12px"
    />
    <ConflictReviewExpand
      :row="inlineRow"
      inline
      @refresh="emit('refresh')"
    />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listConflicts } from '../../api/ai'
import SqlPreviewCell from '../common/SqlPreviewCell.vue'
import AppPagination from '../common/AppPagination.vue'
import TableScrollWrap from '../layout/TableScrollWrap.vue'
import ConflictReviewExpand from './ConflictReviewExpand.vue'
import { formatTime } from '../../shared/utils'
import { DEFAULT_PAGE_SIZE } from '../../shared/pagination'

const props = defineProps({
  /** list=审核 Tab 表格；inline=详情页内联 */
  mode: { type: String, default: 'list' },
  /** 内联模式下的审核数据（来自分析详情 conflictReview） */
  inlineRecord: { type: Object, default: null },
  /** 内联模式：是否仍阻止查看血缘 */
  reviewBlocked: { type: Boolean, default: false }
})

const emit = defineEmits(['refresh'])

const router = useRouter()
const conflicts = ref([])
const loading = ref(false)
const page = ref(1)
const size = ref(DEFAULT_PAGE_SIZE)
const total = ref(0)
const tableRef = ref(null)
const fixActionFilter = ref('ALL')

const inlineRow = computed(() => ({
  ...props.inlineRecord,
  _analyzing: false,
  _proposal: null
}))

onMounted(() => {
  if (props.mode === 'list') loadConflicts()
})

async function loadConflicts() {
  loading.value = true
  try {
    const data = await listConflicts({ page: page.value, size: size.value, fixAction: fixActionFilter.value })
    if (data?.records) {
      conflicts.value = data.records.map(r => ({ ...r, _analyzing: false, _proposal: null }))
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

function canViewLineage(row) {
  return !(row.confidence === 'CONFLICT' && row.fixAction === 'PENDING')
}

function goDetail(id) {
  router.push(`/lineage/${id}`)
}

function openDiagnose(row) {
  tableRef.value?.toggleRowExpansion(row, true)
}

function openManualFromRow(row) {
  tableRef.value?.toggleRowExpansion(row, true)
}

defineExpose({ loadConflicts })
</script>

<style scoped>
.review-list-header {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 12px;
}

.inline-review {
  padding: 4px 0;
}
</style>
