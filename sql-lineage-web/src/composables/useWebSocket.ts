import { ref, onBeforeUnmount } from 'vue'
import type { WsEventEnvelope } from '../api/types'

type WsMessageHandler = (event: WsEventEnvelope) => void

/**
 * WebSocket 实时事件连接（断连后由调用方降级轮询）
 */
export function useWebSocket(onMessage: WsMessageHandler) {
  const connected = ref(false)
  let socket: WebSocket | null = null
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null
  let closedByUser = false
  let retryDelay = 3000

  function buildUrl() {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    return `${protocol}//${window.location.host}/api/v1/ws/events`
  }

  function connect() {
    closedByUser = false
    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
      return
    }

    try {
      socket = new WebSocket(buildUrl())
    } catch (e) {
      scheduleReconnect()
      return
    }

    socket.onopen = () => {
      connected.value = true
      retryDelay = 3000
    }

    socket.onmessage = (evt) => {
      try {
        const data = JSON.parse(evt.data) as WsEventEnvelope
        if (data?.type) {
          onMessage(data)
        }
      } catch {
        // 忽略非 JSON 消息
      }
    }

    socket.onclose = () => {
      connected.value = false
      if (!closedByUser) {
        scheduleReconnect()
      }
    }

    socket.onerror = () => {
      connected.value = false
      socket?.close()
    }
  }

  function scheduleReconnect() {
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
    }
    reconnectTimer = setTimeout(() => {
      retryDelay = Math.min(retryDelay * 2, 30000)
      connect()
    }, retryDelay)
  }

  function disconnect() {
    closedByUser = true
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
      reconnectTimer = null
    }
    socket?.close()
    socket = null
    connected.value = false
  }

  onBeforeUnmount(disconnect)

  return { connected, connect, disconnect }
}
