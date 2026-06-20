import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { fetchNotifications, markNotificationRead, markAllNotificationsRead } from '../api/notification'
import type { HealthStatus, ImportProgressPayload, FlowNodeUpdatePayload } from '../api/types'

/**
 * 通知与健康状态管理 Store
 */
export const useNotificationStore = defineStore('notification', () => {
  const notifications = ref<Record<string, unknown>[]>([])
  const healthStatus = ref<HealthStatus>({
    sidecar: { online: false, latency: 0 },
    mcp: { online: false, toolCount: 0 },
    mq: { online: false, lastConnected: null },
    db: { online: false, poolActive: 0, poolMax: 0 },
    pendingReview: 0,
    pendingRetry: 0,
    queueBacklog: 0
  })
  const wsConnected = ref(false)
  const importProgressMap = ref<Record<string, ImportProgressPayload>>({})
  const lastFlowNodeUpdate = ref<FlowNodeUpdatePayload | null>(null)
  const flowNodeUpdateSeq = ref(0)

  let socket: WebSocket | null = null
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null
  let closedByUser = false
  let retryDelay = 3000

  const unreadCount = computed(() =>
    notifications.value.filter((n) => !n.isRead).length
  )

  function buildWsUrl() {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    return `${protocol}//${window.location.host}/api/v1/ws/events`
  }

  function handleWsPayload(raw: string) {
    try {
      const data = JSON.parse(raw) as { type: string; payload: unknown }
      if (data.type === 'health' && data.payload) {
        healthStatus.value = { ...healthStatus.value, ...(data.payload as HealthStatus) }
      } else if (data.type === 'notification' && data.payload) {
        addNotification(data.payload as Record<string, unknown>)
      } else if (data.type === 'import-progress' && data.payload) {
        const p = data.payload as ImportProgressPayload
        importProgressMap.value[p.taskId] = p
      } else if (data.type === 'flow-node-update' && data.payload) {
        lastFlowNodeUpdate.value = data.payload as FlowNodeUpdatePayload
        flowNodeUpdateSeq.value += 1
      }
    } catch {
      // 忽略解析失败
    }
  }

  function scheduleReconnect() {
    if (closedByUser) return
    if (reconnectTimer) clearTimeout(reconnectTimer)
    reconnectTimer = setTimeout(() => {
      retryDelay = Math.min(retryDelay * 2, 30000)
      connectWebSocket()
    }, retryDelay)
  }

  function connectWebSocket() {
    closedByUser = false
    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
      return
    }
    try {
      socket = new WebSocket(buildWsUrl())
    } catch {
      wsConnected.value = false
      scheduleReconnect()
      return
    }
    socket.onopen = () => {
      wsConnected.value = true
      retryDelay = 3000
    }
    socket.onmessage = (evt) => handleWsPayload(evt.data as string)
    socket.onclose = () => {
      wsConnected.value = false
      scheduleReconnect()
    }
    socket.onerror = () => {
      wsConnected.value = false
      socket?.close()
    }
  }

  function disconnectWebSocket() {
    closedByUser = true
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
      reconnectTimer = null
    }
    socket?.close()
    socket = null
    wsConnected.value = false
  }

  async function fetchNotificationList() {
    try {
      const data = await fetchNotifications({ page: 1, size: 20 }) as Record<string, unknown>[]
      notifications.value = data || []
    } catch (e) {
      console.warn('获取通知列表失败', e)
    }
  }

  async function markRead(id: number | string) {
    try {
      await markNotificationRead(id)
      const idx = notifications.value.findIndex((n) => n.id === id)
      if (idx !== -1) notifications.value[idx].isRead = true
    } catch (e) {
      console.warn('标记已读失败', e)
    }
  }

  async function markAllRead() {
    try {
      await markAllNotificationsRead()
      notifications.value.forEach((n) => { n.isRead = true })
    } catch (e) {
      console.warn('全部已读失败', e)
    }
  }

  async function fetchHealthStatus() {
    try {
      const { default: api } = await import('../api/request')
      const data = await api.get<HealthStatus>('/system/health/summary')
      if (data) {
        healthStatus.value = { ...healthStatus.value, ...(data as HealthStatus) }
      }
    } catch (e) {
      console.warn('获取健康状态失败', e)
    }
  }

  function setHealthStatus(status: Partial<HealthStatus>) {
    healthStatus.value = { ...healthStatus.value, ...status }
  }

  function setWsConnected(val: boolean) {
    wsConnected.value = val
  }

  function addNotification(notification: Record<string, unknown>) {
    notifications.value.unshift(notification)
    if (notifications.value.length > 50) {
      notifications.value = notifications.value.slice(0, 50)
    }
  }

  function getImportProgress(taskId: string) {
    return importProgressMap.value[taskId]
  }

  return {
    notifications, healthStatus, wsConnected, unreadCount, importProgressMap,
    lastFlowNodeUpdate, flowNodeUpdateSeq,
    fetchNotificationList, markRead, markAllRead,
    fetchHealthStatus, setHealthStatus, setWsConnected, addNotification,
    connectWebSocket, disconnectWebSocket, getImportProgress
  }
})
