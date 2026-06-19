<template>
  <div class="statusbar">
    <div class="statusbar-left">
      <!-- Sidecar 状态 -->
      <span class="status-item" @click="goTo('/settings')" title="Sidecar 状态">
        <span class="status-dot" :class="health.sidecar?.online ? 'online' : 'offline'" />
        Sidecar {{ health.sidecar?.online ? `${health.sidecar.latency || 0}ms` : '断连' }}
      </span>

      <!-- MCP 状态 -->
      <span class="status-item" @click="goTo('/settings')" title="MCP 状态">
        <span class="status-dot" :class="health.mcp?.online ? 'online' : 'offline'" />
        MCP {{ health.mcp?.online ? `${health.mcp.toolCount || 0} Tools` : '断连' }}
      </span>

      <!-- Kafka 状态 -->
      <span class="status-item" title="Kafka 状态">
        <span class="status-dot" :class="health.kafka?.online ? 'online' : 'offline'" />
        Kafka {{ health.kafka?.online ? '已连接' : '断连' }}
      </span>

      <!-- 数据库状态 -->
      <span class="status-item" title="数据库状态">
        <span class="status-dot" :class="health.db?.online ? 'online' : 'offline'" />
        DB {{ health.db?.online ? `${health.db.poolActive || 0}/${health.db.poolMax || 0}` : '断连' }}
      </span>
    </div>

    <div class="statusbar-right">
      <!-- 待审核计数 -->
      <span v-if="health.pendingReview > 0" class="status-badge" @click="goTo('/review')">
        待审核 {{ health.pendingReview }}
      </span>
      <!-- 待重试计数 -->
      <span v-if="health.pendingRetry > 0" class="status-badge warning" @click="goTo('/errors')">
        待重试 {{ health.pendingRetry }}
      </span>
      <!-- 队列积压 -->
      <span v-if="health.queueBacklog > 0" class="status-badge warning">
        积压 {{ health.queueBacklog }}
      </span>
    </div>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { useNotificationStore } from '../../stores/notificationStore'

const router = useRouter()
const store = useNotificationStore()

const health = reactive({
  sidecar: { online: false, latency: 0 },
  mcp: { online: false, toolCount: 0 },
  kafka: { online: false, lastConnected: null },
  db: { online: false, poolActive: 0, poolMax: 0 },
  pendingReview: 0,
  pendingRetry: 0,
  queueBacklog: 0
})

let pollTimer = null

function goTo(path) {
  router.push(path)
}

function syncHealth() {
  const s = store.healthStatus
  health.sidecar = s.sidecar || health.sidecar
  health.mcp = s.mcp || health.mcp
  health.kafka = s.kafka || health.kafka
  health.db = s.db || health.db
  health.pendingReview = s.pendingReview ?? 0
  health.pendingRetry = s.pendingRetry ?? 0
  health.queueBacklog = s.queueBacklog ?? 0
}

onMounted(() => {
  store.fetchHealthStatus().then(syncHealth)
  pollTimer = setInterval(async () => {
    await store.fetchHealthStatus()
    syncHealth()
  }, 30000)
})

onBeforeUnmount(() => {
  if (pollTimer) clearInterval(pollTimer)
})
</script>

<style scoped>
.statusbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 32px;
  padding: 0 16px;
  background: var(--color-bg-sidebar, #1a1a2e);
  color: rgba(255, 255, 255, 0.65);
  font-size: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
  flex-shrink: 0;
}

.statusbar-left,
.statusbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.status-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  white-space: nowrap;
}

.status-item:hover {
  color: rgba(255, 255, 255, 0.9);
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
  flex-shrink: 0;
}

.status-dot.online {
  background: #67c23a;
  box-shadow: 0 0 4px rgba(103, 194, 58, 0.5);
}

.status-dot.offline {
  background: #f56c6c;
  box-shadow: 0 0 4px rgba(245, 108, 108, 0.5);
}

.status-dot.warning {
  background: #e6a23c;
  box-shadow: 0 0 4px rgba(230, 162, 60, 0.5);
}

.status-badge {
  display: inline-flex;
  align-items: center;
  padding: 0 8px;
  height: 20px;
  border-radius: 10px;
  background: rgba(230, 162, 60, 0.2);
  color: #e6a23c;
  cursor: pointer;
  font-size: 11px;
}

.status-badge:hover {
  background: rgba(230, 162, 60, 0.35);
}

.status-badge.warning {
  background: rgba(245, 108, 108, 0.2);
  color: #f56c6c;
}

.status-badge.warning:hover {
  background: rgba(245, 108, 108, 0.35);
}
</style>
