<template>
  <div class="conflict-side-panel">
    <div class="conflict-side-panel__header">
      <strong>{{ title }}</strong>
      <el-tag size="small" type="info">{{ relationCount }} 条关系</el-tag>
    </div>
    <div class="conflict-side-panel__body">
      <p v-if="summary" class="side-summary">{{ summary }}</p>
      <p v-else class="side-empty">暂无摘要</p>
      <el-table
        v-if="relations?.length"
        :data="relations"
        size="small"
        stripe
        style="width: 100%"
      >
        <el-table-column prop="sourceTable" label="源表" :min-width="LINEAGE_REL_COL.sourceTable" show-overflow-tooltip />
        <el-table-column prop="sourceColumn" label="源列" :min-width="LINEAGE_REL_COL.sourceColumn" show-overflow-tooltip />
        <el-table-column label="" :width="LINEAGE_REL_COL.arrow">
          <template #default><span class="col-arrow">→</span></template>
        </el-table-column>
        <el-table-column prop="targetTable" label="目标表" :min-width="LINEAGE_REL_COL.targetTable" show-overflow-tooltip />
        <el-table-column prop="targetColumn" label="目标列" :min-width="LINEAGE_REL_COL.targetColumn" show-overflow-tooltip />
        <el-table-column prop="relationType" label="类型" :width="LINEAGE_REL_COL.relationType" />
        <el-table-column label="置信度" :width="LINEAGE_REL_COL.confidence">
          <template #default="{ row }">
            <el-tooltip v-if="row.explainSummary" :content="row.explainSummary" placement="top">
              <span v-if="row.confidence">{{ confidenceLabel(row.confidence) }}</span>
              <span v-else>-</span>
            </el-tooltip>
            <template v-else>
              <span v-if="row.confidence">{{ confidenceLabel(row.confidence) }}</span>
              <span v-else>-</span>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else :description="emptyHint" :image-size="56" />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { confidenceLabel } from '../../shared/utils'
import { LINEAGE_REL_COL } from '../../shared/tableColumns'

const props = defineProps({
  /** 面板标题 */
  title: { type: String, required: true },
  /** 结果摘要 */
  summary: { type: String, default: '' },
  /** 字段关系列表 */
  relations: { type: Array, default: () => [] }
})

const relationCount = computed(() => props.relations?.length || 0)
const emptyHint = computed(() => {
  if (props.title.includes('解析引擎')) return '解析引擎未解析出字段关系'
  if (props.title.includes('AI')) return 'AI 未解析出字段关系'
  return '暂无字段关系'
})
</script>

<style scoped>
.conflict-side-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 6px;
  background: var(--el-bg-color, #fff);
  overflow: hidden;
}

.conflict-side-panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter, #ebeef5);
  flex-shrink: 0;
  font-size: 13px;
}

.conflict-side-panel__body {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 10px 12px;
}

.side-summary {
  margin: 0 0 10px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-regular);
}

.side-empty {
  margin: 0 0 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.arrow {
  color: var(--el-text-color-secondary);
}
</style>
