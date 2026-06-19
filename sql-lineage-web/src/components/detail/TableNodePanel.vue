<template>
  <el-table :data="nodes" v-loading="loading" stripe style="width: 100%" @row-click="handleRowClick">
    <el-table-column prop="name" label="表名" min-width="180" show-overflow-tooltip />
    <el-table-column prop="source" label="数据源" width="120" />
    <el-table-column prop="rowCount" label="行数" width="80" align="right" />
    <el-table-column prop="columnCount" label="列数" width="80" align="right" />
    <el-table-column label="操作" width="80" fixed="right">
      <template #default="{ row }">
        <el-button text size="small" @click.stop="$emit('node-click', row)">详情</el-button>
      </template>
    </el-table-column>
  </el-table>
  <el-empty v-if="!nodes?.length && !loading" description="暂无表节点数据" :image-size="60" />
</template>

<script setup>
defineProps({
  nodes: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['node-click'])

function handleRowClick(row) {
  emit('node-click', row)
}
</script>
