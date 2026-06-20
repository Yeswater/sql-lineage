<template>
  <el-popover
    placement="top-start"
    :width="560"
    trigger="hover"
    :show-after="200"
    popper-class="sql-preview-popover"
  >
    <template #reference>
      <span class="sql-preview-ref" :class="{ multiline: lines > 1 }" :style="lineClampStyle">{{ displayText }}</span>
    </template>
    <div class="sql-preview-panel">
      <div class="sql-preview-toolbar">
        <span class="sql-preview-title">完整 SQL</span>
        <el-button size="small" type="primary" link @click="copySql">
          <el-icon><DocumentCopy /></el-icon> 复制
        </el-button>
      </div>
      <pre class="sql-preview-formatted">{{ formattedSql }}</pre>
    </div>
  </el-popover>
</template>

<script setup>
import { computed } from 'vue'
import { DocumentCopy } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { formatSqlPreview, truncateSql } from '../../shared/utils'

const props = defineProps({
  sql: { type: String, default: '' },
  maxLen: { type: Number, default: 48 },
  /** 列表展示行数，>1 时启用 line-clamp */
  lines: { type: Number, default: 1 }
})

const displayText = computed(() => truncateSql(props.sql, props.maxLen))
const formattedSql = computed(() => formatSqlPreview(props.sql))
const lineClampStyle = computed(() =>
  props.lines > 1 ? { WebkitLineClamp: String(props.lines) } : {}
)

async function copySql() {
  if (!props.sql) return
  try {
    await navigator.clipboard.writeText(props.sql)
    ElMessage.success('已复制 SQL')
  } catch {
    ElMessage.error('复制失败')
  }
}
</script>

<style scoped>
.sql-preview-ref {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  color: var(--el-text-color-regular);
  cursor: help;
  display: inline-block;
  max-width: 100%;
}

.sql-preview-ref.multiline {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  overflow: hidden;
  white-space: normal;
  word-break: break-all;
  line-height: 1.45;
}
.sql-preview-panel {
  max-height: 360px;
  overflow: auto;
}
.sql-preview-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.sql-preview-title {
  font-size: 13px;
  font-weight: 600;
}
.sql-preview-formatted {
  margin: 0;
  padding: 10px;
  background: var(--el-fill-color-light);
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
