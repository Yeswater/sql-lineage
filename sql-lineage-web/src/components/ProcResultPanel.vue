<template>
  <div class="proc-result-panel">
    <!-- 存储过程摘要 -->
    <el-card shadow="never" style="margin-bottom: 16px">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <strong>存储过程分析结果</strong>
          <el-tag type="success" size="small">
            {{ data.innerSqls?.length || 0 }} 条内部 SQL
          </el-tag>
        </div>
      </template>

      <el-descriptions :column="2" border size="small" v-if="data">
        <el-descriptions-item label="源表数">
          {{ data.mergedSourceTables?.length || 0 }}
        </el-descriptions-item>
        <el-descriptions-item label="目标表数">
          {{ data.mergedTargetTables?.length || 0 }}
        </el-descriptions-item>
        <el-descriptions-item label="字段关系数" :span="2">
          {{ data.mergedRelations?.length || 0 }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 源表标签 -->
      <div style="margin-top: 12px" v-if="data?.mergedSourceTables?.length">
        <strong>源表：</strong>
        <el-tag
          v-for="t in data.mergedSourceTables"
          :key="t"
          size="small"
          style="margin: 0 4px 4px 0"
        >{{ t }}</el-tag>
      </div>

      <!-- 目标表标签 -->
      <div style="margin-top: 8px" v-if="data?.mergedTargetTables?.length">
        <strong>目标表：</strong>
        <el-tag
          v-for="t in data.mergedTargetTables"
          :key="t"
          type="success"
          size="small"
          style="margin: 0 4px 4px 0"
        >{{ t }}</el-tag>
      </div>
    </el-card>

    <!-- 内部 SQL 列表 -->
    <el-card shadow="never">
      <template #header>
        <strong>内部 SQL 列表</strong>
      </template>

      <el-table :data="data.innerSqls || []" stripe size="small" style="width: 100%">
        <el-table-column type="index" label="#" width="50" />
        <el-table-column label="SQL 片段" min-width="500">
          <template #default="{ row }">
            <div class="sql-preview">{{ row.sqlText }}</div>
          </template>
        </el-table-column>
        <el-table-column label="源表" min-width="120">
          <template #default="{ row }">
            <el-tag
              v-for="t in (row.sourceTables || [])"
              :key="t"
              size="small"
              style="margin: 0 2px 2px 0"
            >{{ t }}</el-tag>
            <span v-if="!row.sourceTables?.length">-</span>
          </template>
        </el-table-column>
        <el-table-column label="目标表" min-width="120">
          <template #default="{ row }">
            <el-tag
              v-for="t in (row.targetTables || [])"
              :key="t"
              type="success"
              size="small"
              style="margin: 0 2px 2px 0"
            >{{ t }}</el-tag>
            <span v-if="!row.targetTables?.length">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag v-if="row.success" type="success" size="small">完成</el-tag>
            <el-tag v-else type="danger" size="small">失败</el-tag>
          </template>
        </el-table-column>
      </el-table>

      <el-empty
        v-if="!data.innerSqls?.length"
        description="未提取到内部 SQL 语句"
        :image-size="80"
      />
    </el-card>
  </div>
</template>

<script setup>
defineProps({
  data: { type: Object, default: () => ({}) }
})
</script>

<style scoped>
.sql-preview {
  font-family: 'SF Mono', Monaco, monospace;
  font-size: 11px;
  color: #555;
  background: #f5f5f5;
  padding: 4px 8px;
  border-radius: 4px;
  line-height: 1.5;
  max-height: 60px;
  overflow-y: auto;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
