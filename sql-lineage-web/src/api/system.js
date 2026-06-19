import api from './request'
import axios from 'axios'

/** 获取所有线程池状态 */
export function getThreadPoolStatus() {
  return api.get('/system/thread-pools')
}

/** 动态调整线程池并发量 */
export function updateThreadPool(poolName, corePoolSize, maxPoolSize) {
  return api.put(`/system/thread-pools/${poolName}`, { corePoolSize, maxPoolSize })
}

/** 分页查询批处理任务 */
export function getRecentTasks(params = {}) {
  return api.get('/system/tasks/recent', { params: { page: params.page || 1, size: params.size || 20 } })
}

/** 查询任务详情 */
export function getTaskDetail(taskId) {
  return api.get(`/system/tasks/${taskId}`)
}

/** 分页查询错误日志 */
export function listErrorLogs(page = 1, size = 20, retryStatus = '') {
  const params = { page, size }
  if (retryStatus) params.retryStatus = retryStatus
  return api.get('/system/error-logs', { params })
}

/** 重试单个错误日志 */
export function retryErrorLog(id) {
  return api.post(`/system/error-logs/${id}/retry`)
}

/** 重试任务中所有错误 */
export function retryTaskErrors(taskId) {
  return api.post(`/system/tasks/${taskId}/retry-all`)
}

/** 查询流程节点 */
export function getFlowNodes(params) {
  return api.get('/system/flow-nodes', { params })
}

/** 获取 SQLGlot Sidecar 连接状态 */
export function getSidecarStatus() {
  return api.get('/system/parser/sidecar-status')
}

/** 获取 Actuator 健康状态（不走 /api/v1 前缀） */
export function getSystemHealth() {
  return axios.get('/actuator/health').then(res => res.data)
}

export default api
