<template>
  <el-popover
    placement="bottom-end"
    :width="320"
    trigger="click"
    @show="handleShow"
  >
    <template #reference>
      <el-badge :value="store.unreadCount" :hidden="store.unreadCount === 0" :max="99" class="notification-badge">
        <el-button :icon="Bell" text class="notification-btn" />
      </el-badge>
    </template>

    <div class="notification-panel">
      <div class="notification-header">
        <span class="notification-title">通知</span>
        <el-button
          v-if="store.unreadCount > 0"
          text
          size="small"
          @click="handleMarkAllRead"
        >全部已读</el-button>
      </div>

      <div v-if="store.notifications.length === 0" class="notification-empty">
        暂无通知
      </div>

      <div v-else class="notification-list">
        <div
          v-for="notif in displayNotifications"
          :key="notif.id"
          class="notification-item"
          :class="{ unread: !notif.isRead }"
          @click="handleClick(notif)"
        >
          <el-icon :size="16" :color="getTypeColor(notif.type)" class="notif-icon">
            <component :is="getTypeIcon(notif.type)" />
          </el-icon>
          <div class="notif-content">
            <div class="notif-title">{{ notif.title }}</div>
            <div class="notif-time">{{ formatTime(notif.createdAt) }}</div>
          </div>
          <div v-if="!notif.isRead" class="notif-unread-dot" />
        </div>
      </div>
    </div>
  </el-popover>
</template>

<script setup>
import { computed } from 'vue'
import { Bell, WarningFilled, CircleCheckFilled, CircleCloseFilled, Link, Connection, DataBoard } from '@element-plus/icons-vue'
import { useNotificationStore } from '../../stores/notificationStore'
import dayjs from 'dayjs'

const store = useNotificationStore()

const displayNotifications = computed(() => store.notifications.slice(0, 10))

function formatTime(time) {
  if (!time) return '-'
  return dayjs(time).format('MM-DD HH:mm')
}

function getTypeColor(type) {
  const map = {
    CONFLICT_PENDING: '#e6a23c',
    IMPORT_COMPLETED: '#67c23a',
    IMPORT_FAILED: '#f56c6c',
    SIDECAR_OFFLINE: '#f56c6c',
    KAFKA_OFFLINE: '#f56c6c',
    QUEUE_BACKLOG: '#e6a23c'
  }
  return map[type] || '#909399'
}

function getTypeIcon(type) {
  const map = {
    CONFLICT_PENDING: WarningFilled,
    IMPORT_COMPLETED: CircleCheckFilled,
    IMPORT_FAILED: CircleCloseFilled,
    SIDECAR_OFFLINE: Link,
    KAFKA_OFFLINE: Connection,
    QUEUE_BACKLOG: DataBoard
  }
  return map[type] || Bell
}

function handleShow() {
  store.fetchNotificationList()
}

function handleClick(notif) {
  if (!notif.isRead) {
    store.markRead(notif.id)
  }
}

function handleMarkAllRead() {
  store.markAllRead()
}
</script>

<style scoped>
.notification-badge {
  display: flex;
  align-items: center;
}

.notification-btn {
  color: var(--color-shell-icon) !important;
  font-size: 18px;
}

.notification-btn:hover {
  color: var(--color-shell-icon-hover) !important;
  background: var(--color-bg-hover) !important;
}

.notification-panel {
  max-height: 400px;
  overflow-y: auto;
}

.notification-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 8px;
  border-bottom: 1px solid var(--el-border-color-light, #ebeef5);
  margin-bottom: 8px;
}

.notification-title {
  font-size: 14px;
  font-weight: 600;
}

.notification-empty {
  text-align: center;
  padding: 24px 0;
  color: var(--el-text-color-placeholder, #c0c4cc);
  font-size: 13px;
}

.notification-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.notification-item {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 8px;
  border-radius: 6px;
  cursor: pointer;
  transition: background 0.2s;
}

.notification-item:hover {
  background: var(--el-color-primary-light-9, #ecf5ff);
}

.notification-item.unread {
  background: rgba(64, 158, 255, 0.05);
}

.notif-icon {
  flex-shrink: 0;
  margin-top: 2px;
}

.notif-content {
  flex: 1;
  min-width: 0;
}

.notif-title {
  font-size: 13px;
  color: var(--el-text-color-primary, #303133);
  line-height: 1.4;
}

.notif-time {
  font-size: 11px;
  color: var(--el-text-color-placeholder, #c0c4cc);
  margin-top: 2px;
}

.notif-unread-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #409eff;
  flex-shrink: 0;
  margin-top: 6px;
}
</style>
