<template>
  <span class="sidecar-status">
    <el-tag :type="connected ? 'success' : 'info'" effect="dark">
      <span class="sidecar-status__inner">
        <span class="sidecar-status__dot" :class="{ up: connected }" />
        {{ connected ? '已连接' : '未连接' }}
      </span>
    </el-tag>
    <span v-if="connected && mode === 'sqlglot'" class="sidecar-status__meta">
      响应 {{ latency }}　版本 {{ version || 'unknown' }}
    </span>
    <span v-else-if="!connected && mode === 'sqlglot'" class="sidecar-status__meta">
      Sidecar 连接后 SQLGlot 引擎自动可用
    </span>
    <span v-else-if="mode === 'auto'" class="sidecar-status__meta">
      SQLGlot 可用时优先处理非 PostgreSQL 方言
    </span>
  </span>
</template>

<script setup>
defineProps({
  connected: { type: Boolean, default: false },
  latency: { type: String, default: '-' },
  version: { type: String, default: '' },
  /** sqlglot | auto */
  mode: { type: String, default: 'sqlglot' }
})
</script>

<style scoped>
.sidecar-status {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.sidecar-status__inner {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.sidecar-status__dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #bbb;
  display: inline-block;
}

.sidecar-status__dot.up {
  background: #67c23a;
}

.sidecar-status__meta {
  font-size: 12px;
  color: var(--color-text-muted, #909399);
}
</style>
