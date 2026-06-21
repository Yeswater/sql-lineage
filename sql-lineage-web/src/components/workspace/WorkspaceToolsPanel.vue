<template>
  <div class="tools-panel">
    <div class="tools-panel__head">
      <span class="tools-panel__title">Agent 工具</span>
      <el-button text size="small" :loading="loading" @click="load">刷新</el-button>
    </div>
    <div v-loading="loading" class="tools-panel__body">
      <el-table :data="tools" stripe size="small" style="width: 100%">
        <el-table-column prop="name" label="工具名" min-width="140" show-overflow-tooltip />
        <el-table-column prop="description" label="说明" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="88">
          <template #default="{ row }">
            <el-button text size="small" @click="copyCurl(row.name)">复制</el-button>
          </template>
        </el-table-column>
      </el-table>
      <p class="tools-panel__hint">
        完整说明见
        <router-link to="/settings/mcp-doc">接入文档</router-link>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getToolManifest, type ToolDefinition } from '../../api/ai'

const loading = ref(false)
const tools = ref<ToolDefinition[]>([])

async function load() {
  loading.value = true
  try {
    const res = await getToolManifest()
    tools.value = res?.tools || []
  } catch {
    tools.value = []
  } finally {
    loading.value = false
  }
}

async function copyCurl(toolName: string) {
  const sample = `curl -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \\
  -d '{"message":"请调用 ${toolName}","history":"[]"}' \\
  /api/v1/ai/chat`
  try {
    await navigator.clipboard.writeText(sample)
    ElMessage.success('已复制 Chat 调用示例')
  } catch {
    ElMessage.error('复制失败')
  }
}

onMounted(load)
</script>

<style scoped>
.tools-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.tools-panel__head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);
}

.tools-panel__title {
  font-size: 13px;
  font-weight: 600;
}

.tools-panel__body {
  flex: 1;
  overflow: auto;
  padding: 10px;
}

.tools-panel__hint {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
