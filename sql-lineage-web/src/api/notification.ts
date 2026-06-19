import api from './request'

/** 获取通知列表 */
export function fetchNotifications(params = {}) {
  return api.get('/notifications', { params })
}

/** 标记单条通知已读 */
export function markNotificationRead(id: number | string) {
  return api.put(`/notifications/${id}/read`)
}

/** 获取未读通知数量 */
export function getUnreadCount() {
  return api.get('/notifications/unread-count')
}

/** 标记全部已读 */
export function markAllNotificationsRead() {
  return api.put('/notifications/read-all')
}
