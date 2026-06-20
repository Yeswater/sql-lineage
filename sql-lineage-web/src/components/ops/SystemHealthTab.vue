<template>
  <div class="ops-tab-page ops-tab-page--scroll system-health">
    <!-- 服务状态 -->
    <el-card shadow="never" style="margin-bottom: 16px">
      <template #header><strong>服务状态</strong></template>
      <div v-if="health.services?.length > 0" class="health-list">
        <div v-for="svc in health.services" :key="svc.name" class="health-item">
          <span class="health-dot" :class="svc.status === 'UP' ? 'up' : 'down'" />
          <span class="health-name">{{ svc.name }}</span>
          <span class="health-detail" v-if="svc.latencyMs !== undefined">延迟: {{ svc.latencyMs }}ms</span>
          <span class="health-detail" v-else-if="svc.status === 'DOWN'">异常</span>
        </div>
      </div>
      <el-empty v-else description="暂无服务数据" :image-size="80" />
    </el-card>

    <!-- 中间件状态 -->
    <el-card shadow="never" style="margin-bottom: 16px">
      <template #header><strong>中间件状态</strong></template>
      <div v-if="health.middleware?.length > 0" class="health-list">
        <div v-for="mw in health.middleware" :key="mw.name" class="health-item">
          <span class="health-dot" :class="mw.status === 'UP' ? 'up' : 'down'" />
          <span class="health-name">{{ mw.name }}</span>
          <span class="health-detail" v-if="mw.lag !== undefined">lag: {{ mw.lag }}</span>
          <span class="health-detail" v-if="mw.connections">连接数: {{ mw.connections }}</span>
        </div>
      </div>
      <el-empty v-else description="暂无中间件数据" :image-size="80" />
    </el-card>

    <!-- 资源使用 -->
    <el-card shadow="never">
      <template #header><strong>资源使用</strong></template>
      <div v-if="health.resources" class="resource-list">
        <div class="resource-item">
          <span class="resource-label">CPU</span>
          <el-progress :percentage="health.resources.cpuUsage || 0" :stroke-width="14" :color="resourceColor(health.resources.cpuUsage)" />
        </div>
        <div class="resource-item">
          <span class="resource-label">内存</span>
          <el-progress :percentage="health.resources.memoryUsage || 0" :stroke-width="14" :color="resourceColor(health.resources.memoryUsage)" />
        </div>
        <div class="resource-item">
          <span class="resource-label">磁盘</span>
          <el-progress :percentage="health.resources.diskUsage || 0" :stroke-width="14" :color="resourceColor(health.resources.diskUsage)" />
        </div>
      </div>
      <el-empty v-else description="暂无资源数据" :image-size="80" />
    </el-card>
  </div>
</template>

<script setup>
import { reactive, onMounted } from 'vue'

const health = reactive({
  services: [],
  middleware: [],
  resources: { cpuUsage: 0, memoryUsage: 0, diskUsage: 0 }
})

function resourceColor(percent) {
  if (percent >= 80) return '#f56c6c'
  if (percent >= 60) return '#e6a23c'
  return '#67c23a'
}

async function fetchData() {
  try {
    const { default: api } = await import('../../api/request')
    const data = await api.get('/ops/health')
    if (data) {
      health.services = data.services || []
      health.middleware = data.middleware || []
      health.resources = data.resources || { cpuUsage: 0, memoryUsage: 0, diskUsage: 0 }
    }
  } catch {
    // 健康数据不可用时保持空状态
  }
}

onMounted(fetchData)
</script>

<style scoped>
.ops-tab-page {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.ops-tab-page--scroll {
  overflow-y: auto;
}

.health-list { display: flex; flex-direction: column; gap: 12px; }
.health-item { display: flex; align-items: center; gap: 12px; padding: 8px 12px; background: var(--el-color-primary-light-9, #f5f7fa); border-radius: 6px; }
.health-dot { width: 10px; height: 10px; border-radius: 50%; flex-shrink: 0; }
.health-dot.up { background: #67c23a; box-shadow: 0 0 4px rgba(103,194,58,0.5); }
.health-dot.down { background: #f56c6c; box-shadow: 0 0 4px rgba(245,108,108,0.5); }
.health-name { font-weight: 500; font-size: 14px; min-width: 120px; }
.health-detail { font-size: 12px; color: var(--el-text-color-secondary, #606266); }
.resource-list { display: flex; flex-direction: column; gap: 16px; }
.resource-item { display: flex; align-items: center; gap: 12px; }
.resource-label { min-width: 60px; font-size: 14px; font-weight: 500; }
</style>
