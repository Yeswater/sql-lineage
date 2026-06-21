<template>
  <el-table :data="relations" v-loading="loading" stripe style="width: 100%" @row-click="handleRowClick">
    <el-table-column prop="sourceTable" label="源表" :min-width="LINEAGE_REL_COL.sourceTable" show-overflow-tooltip />
    <el-table-column prop="sourceColumn" label="源字段" :min-width="LINEAGE_REL_COL.sourceColumn" show-overflow-tooltip />
    <el-table-column prop="targetTable" label="目标表" :min-width="LINEAGE_REL_COL.targetTable" show-overflow-tooltip />
    <el-table-column prop="targetColumn" label="目标字段" :min-width="LINEAGE_REL_COL.targetColumn" show-overflow-tooltip />
    <el-table-column prop="relationType" label="关系类型" :width="LINEAGE_REL_COL.relationType">
      <template #default="{ row }">
        <el-tag :type="relationTag(row.relationType)" size="small">{{ row.relationType }}</el-tag>
      </template>
    </el-table-column>
    <el-table-column label="置信度" :width="LINEAGE_REL_COL.confidence">
      <template #default="{ row }">
        <el-tooltip v-if="row.explainSummary" :content="row.explainSummary" placement="top">
          <span>{{ confidenceLabel(row.confidence) }}</span>
        </el-tooltip>
        <span v-else>{{ confidenceLabel(row.confidence) }}</span>
      </template>
    </el-table-column>
  </el-table>
  <el-skeleton v-if="loading && !relations?.length" :rows="3" animated style="padding: 16px" />
  <el-empty v-if="!relations?.length && !loading" description="暂无字段关系数据" :image-size="60" />
</template>

<script setup>
import { confidenceLabel } from '../../shared/utils'
import { LINEAGE_REL_COL } from '../../shared/tableColumns'

defineProps({
  relations: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['relation-click'])

function relationTag(type) {
  const map = { direct: 'success', indirect: 'warning', transform: 'info' }
  return map[type] || 'info'
}

function handleRowClick(row) {
  emit('relation-click', row)
}
</script>
