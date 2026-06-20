<template>
  <div class="all-datasource-tree">
    <el-input
      v-model="filterText"
      placeholder="搜索数据源、表或列..."
      clearable
      size="small"
      class="tree-filter"
    >
      <template #prefix>
        <el-icon><Search /></el-icon>
      </template>
    </el-input>

    <div v-if="!datasources.length" class="tree-empty">
      <el-empty description="暂无已登记数据源" :image-size="64" />
      <p class="tree-hint">请先在「管理」中新增并同步数据源</p>
    </div>

    <el-tree
      v-else
      ref="treeRef"
      :key="treeKey"
      class="navicat-tree"
      node-key="id"
      lazy
      :load="loadNode"
      :props="treeProps"
      :filter-node-method="filterNode"
      highlight-current
      :expand-on-click-node="false"
      :default-expanded-keys="defaultExpandedKeys"
      @node-click="handleNodeClick"
    >
      <template #default="{ node, data }">
        <span
          class="tree-node"
          :class="[
            'tree-node--' + data.nodeType,
            { 'tree-node--has-lineage': data.hasLineage }
          ]"
        >
          <el-icon class="node-icon">
            <Connection v-if="data.nodeType === 'datasource'" />
            <Folder v-else-if="data.nodeType === 'schema'" />
            <Grid v-else-if="data.nodeType === 'table'" />
            <Coin v-else />
          </el-icon>
          <span class="node-label" :title="node.label">{{ node.label }}</span>
        </span>
      </template>
    </el-tree>
  </div>
</template>

<script setup>
import { ref, watch, computed } from 'vue'
import { Search, Folder, Grid, Coin, Connection } from '@element-plus/icons-vue'
import { listDatasourceSchemas, listDatasourceTables, listDatasourceColumns } from '../../api/datasource'
import { fetchLineageColumnsByTable } from '../../api/lineageBrowse'

const props = defineProps({
  /** 全部数据源列表 */
  datasources: { type: Array, default: () => [] },
  /** 当前选中数据源 ID */
  selectedDatasourceId: { type: [Number, String], default: null },
  /** 当前选中表名 */
  selectedTable: { type: String, default: '' },
  /** 当前选中列名 */
  selectedColumn: { type: String, default: '' }
})

const emit = defineEmits(['select'])

const treeRef = ref(null)
const filterText = ref('')
const treeKey = ref(0)

const treeProps = {
  label: 'label',
  isLeaf: 'isLeaf'
}

const defaultExpandedKeys = computed(() => {
  if (!props.selectedDatasourceId) return []
  return [`ds:${props.selectedDatasourceId}`]
})

watch(() => props.datasources, () => {
  treeKey.value += 1
}, { deep: true })

watch(filterText, (val) => {
  treeRef.value?.filter(val)
})

function requiresSchema(type = '') {
  const lower = String(type).toLowerCase()
  return lower.includes('postgres') || lower.includes('clickhouse')
}

function filterNode(value, data) {
  if (!value) return true
  return (data.label || '').toLowerCase().includes(value.toLowerCase())
    || (data.searchText || '').toLowerCase().includes(value.toLowerCase())
}

function findDatasource(id) {
  return props.datasources.find((ds) => ds.id === id) || null
}

/** 懒加载：数据源 → Schema → 表 → 列 */
async function loadNode(node, resolve) {
  try {
    if (node.level === 0) {
      resolve((props.datasources || []).map((ds) => ({
        id: `ds:${ds.id}`,
        label: ds.name || `数据源 ${ds.id}`,
        nodeType: 'datasource',
        datasourceId: ds.id,
        datasourceType: ds.type,
        searchText: `${ds.name} ${ds.type} ${ds.databaseName || ''}`,
        isLeaf: false
      })))
      return
    }

    const data = node.data

    if (data.nodeType === 'datasource') {
      const ds = findDatasource(data.datasourceId)
      if (!ds) {
        resolve([])
        return
      }
      if (requiresSchema(ds.type)) {
        const schemas = await listDatasourceSchemas(data.datasourceId) || []
        resolve(schemas.map((schema) => ({
          id: `schema:${data.datasourceId}:${schema}`,
          label: schema,
          nodeType: 'schema',
          datasourceId: data.datasourceId,
          schema,
          isLeaf: false
        })))
      } else {
        const tables = await listDatasourceTables(data.datasourceId) || []
        resolve(tables.map((table) => buildTableNode(data.datasourceId, null, table)))
      }
      return
    }

    if (data.nodeType === 'schema') {
      const tables = await listDatasourceTables(data.datasourceId, data.schema) || []
      resolve(tables.map((table) => buildTableNode(data.datasourceId, data.schema, table)))
      return
    }

    if (data.nodeType === 'table') {
      const columns = await listDatasourceColumns(
        data.datasourceId,
        data.table,
        data.schema || undefined
      ) || []
      let lineageColumnSet = new Set()
      try {
        const lineageCols = await fetchLineageColumnsByTable(data.table) || []
        lineageColumnSet = new Set(lineageCols.map(c => String(c).toLowerCase()))
      } catch {
        lineageColumnSet = new Set()
      }
      resolve(columns.map((col) => ({
        id: `column:${data.datasourceId}:${data.schema || ''}.${data.table}.${col}`,
        label: col,
        nodeType: 'column',
        datasourceId: data.datasourceId,
        schema: data.schema || '',
        table: data.table,
        column: col,
        hasLineage: lineageColumnSet.has(String(col).toLowerCase()),
        isLeaf: true
      })))
      return
    }

    resolve([])
  } catch {
    resolve([])
  }
}

function buildTableNode(datasourceId, schema, table) {
  const simpleName = table.includes('.') ? table.split('.').pop() : table
  const schemaName = schema || (table.includes('.') ? table.split('.')[0] : '')
  const fullTable = table.includes('.') ? table : (schemaName ? `${schemaName}.${simpleName}` : simpleName)
  return {
    id: `table:${datasourceId}:${fullTable}`,
    label: simpleName,
    nodeType: 'table',
    datasourceId,
    schema: schemaName,
    table: fullTable,
    searchText: fullTable,
    isLeaf: false
  }
}

function handleNodeClick(data) {
  if (data.nodeType === 'datasource') {
    emit('select', {
      datasourceId: data.datasourceId,
      schema: '',
      table: '',
      column: ''
    })
    return
  }
  if (data.nodeType === 'table') {
    emit('select', {
      datasourceId: data.datasourceId,
      schema: data.schema || '',
      table: data.table,
      column: ''
    })
  } else if (data.nodeType === 'column') {
    emit('select', {
      datasourceId: data.datasourceId,
      schema: data.schema || '',
      table: data.table,
      column: data.column
    })
  }
}

function refresh() {
  treeKey.value += 1
}

defineExpose({ refresh })
</script>

<style scoped>
.all-datasource-tree {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 320px;
}

.tree-filter {
  margin-bottom: 8px;
  flex-shrink: 0;
}

.navicat-tree {
  flex: 1;
  overflow: auto;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 4px;
  padding: 4px 0;
  font-size: 13px;
}

.navicat-tree :deep(.el-tree-node__content) {
  height: 28px;
  border-radius: 3px;
}

.navicat-tree :deep(.el-tree-node.is-current > .el-tree-node__content) {
  background: var(--el-color-primary-light-9, #ecf5ff);
}

.tree-node {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: calc(100% - 24px);
}

.node-icon {
  flex-shrink: 0;
  font-size: 14px;
  color: var(--el-text-color-secondary, #909399);
}

.tree-node--datasource .node-icon {
  color: #409eff;
}

.tree-node--schema .node-icon {
  color: #e6a23c;
}

.tree-node--table .node-icon {
  color: #409eff;
}

.tree-node--column .node-icon {
  color: #67c23a;
}

.navicat-tree :deep(.el-tree-node__content:has(.tree-node--has-lineage)) {
  background: var(--el-color-success-light-9, #f0f9eb);
}

.navicat-tree :deep(.el-tree-node.is-current > .el-tree-node__content:has(.tree-node--has-lineage)) {
  background: var(--el-color-success-light-7, #e1f3d8);
}

.node-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tree-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 16px 8px;
}

.tree-hint {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
  text-align: center;
}
</style>
