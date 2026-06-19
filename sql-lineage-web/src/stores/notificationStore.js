import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { fetchNotifications, markNotificationRead, markAllNotificationsRead, getUnreadCount } from '../api/notification'

/**
 * 通知与健康状态管理 Store
 */
export const useNotificationStore = defineStore('notification', () => {
  const notifications = ref([])
  const healthStatus = ref({
    sidecar: { online: false, latency: 0 },
    mcp: { online: false, toolCount: 0 },
    kafka: { online: false, lastConnected: null },
    db: { online: false, poolActive: 0, poolMax: 0 },
    pendingReview: 0,
    pendingRetry: 0,
    queueBacklog: 0
  })
  const wsConnected = ref(false)

  const unreadCount = computed(() =>
    notifications.value.filter(n => !n.isRead).length
  )

  async function fetchNotificationList() {
    try {
      const data = await fetchNotifications({ page: 1, size: 20 })
      notifications.value = data || []
    } catch (e) {
      console.warn('获取通知列表失败', e)
    }
  }

  async function markRead(id) {
    try {
      await markNotificationRead(id)
      const idx = notifications.value.findIndex(n => n.id === id)
      if (idx !== -1) {
        notifications.value[idx].isRead = true
      }
    } catch (e) {
      console.warn('标记已读失败', e)
    }
  }

  async function markAllRead() {
    try {
      await markAllNotificationsRead()
      notifications.value.forEach(n => { n.isRead = true })
    } catch (e) {
      console.warn('全部已读失败', e)
    }
  }

  async function fetchHealthStatus() {
    try {
      const { default: api } = await import('../api/request')
      const data = await api.get('/system/health/summary')
      if (data) {
        healthStatus.value = { ...healthStatus.value, ...data }
      }
    } catch (e) {
      console.warn('获取健康状态失败', e)
    }
  }

  function setHealthStatus(status) {
    healthStatus.value = { ...healthStatus.value, ...status }
  }

  function setWsConnected(val) {
    wsConnected.value = val
  }

  function addNotification(notification) {
    notifications.value.unshift(notification)
    if (notifications.value.length > 50) {
      notifications.value = notifications.value.slice(0, 50)
    }
  }

  return {
    notifications, healthStatus, wsConnected, unreadCount,
    fetchNotificationList, markRead, markAllRead,
    fetchHealthStatus, setHealthStatus, setWsConnected, addNotification
  }
})
