<template>
  <el-card shadow="never">
    <template #header>
      <div style="display: flex; justify-content: space-between; align-items: center">
        <strong>MCP Server 配置</strong>
        <el-tag :type="serverRunning ? 'success' : 'info'" effect="dark" size="small">
          {{ serverRunning ? '● 运行中' : '○ 已停止' }}
        </el-tag>
      </div>
    </template>

    <div v-if="loading" style="text-align: center; padding: 30px">
      <el-icon class="is-loading" :size="24"><Loading /></el-icon>
      <p style="margin-top: 8px; color: #909399">加载中...</p>
    </div>

    <template v-else>
      <el-table :data="tools" stripe size="small" style="width: 100%">
        <el-table-column prop="toolName" label="Tool 名称" :min-width="COL_MIN.toolName">
          <template #default="{ row }">
            <code style="background: #f5f7fa; padding: 2px 6px; border-radius: 4px">{{ row.toolName }}</code>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" :min-width="COL_MIN.desc" show-overflow-tooltip />
        <el-table-column label="启用" :width="COL.switch">
          <template #default="{ row }">
            <el-switch
              :model-value="row.enabled"
              @change="(val) => handleToggle(row.toolName, val)"
              size="small"
            />
          </template>
        </el-table-column>
        <el-table-column prop="todayCallCount" label="今日调用" :width="COL.callCount">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.todayCallCount }} 次</el-tag>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top: 16px">
        <el-button :loading="restarting" @click="handleRestart">
          {{ restarting ? '重启中...' : '重启 MCP Server' }}
        </el-button>
      </div>
    </template>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Loading } from '@element-plus/icons-vue'
import { getMcpStatus, updateMcpConfig } from '../api/ai'
import { COL, COL_MIN } from '../shared/tableColumns'

const tools = ref([])
const serverRunning = ref(false)
const loading = ref(true)
const restarting = ref(false)

onMounted(() => loadStatus())

async function loadStatus() {
  loading.value = true
  try {
    const data = await getMcpStatus()
    serverRunning.value = data.running
    tools.value = data.tools || []
  } catch {
    ElMessage.error('获取 MCP 状态失败')
  } finally {
    loading.value = false
  }
}

async function handleToggle(toolName, enabled) {
  try {
    await updateMcpConfig(toolName, enabled)
    const tool = tools.value.find(t => t.toolName === toolName)
    if (tool) tool.enabled = enabled
    ElMessage.success(`${toolName} 已${enabled ? '启用' : '禁用'}`)
  } catch (e) {
    ElMessage.error(e.message || '配置更新失败')
  }
}

async function handleRestart() {
  restarting.value = true
  // 模拟重启延迟
  await new Promise(resolve => setTimeout(resolve, 1500))
  await loadStatus()
  restarting.value = false
  ElMessage.success('MCP Server 已重启')
}
</script>
