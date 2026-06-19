import axios from 'axios'

const api = axios.create({
  baseURL: '/api/v1/system',
  timeout: 30000
})

// 响应拦截器：统一解包 Result 结构
api.interceptors.response.use(
  (response) => {
    const data = response.data
    if (data && typeof data === 'object' && 'code' in data) {
      if (data.code !== 200) {
        return Promise.reject(new Error(data.message || '请求失败'))
      }
      response.data = data.data
    }
    return response
  },
  (error) => {
    return Promise.reject(error)
  }
)

/**
 * 获取所有线程池状态
 */
export function getThreadPoolStatus() {
  return api.get('/thread-pools')
}

/**
 * 动态调整线程池并发量
 */
export function updateThreadPool(poolName, corePoolSize, maxPoolSize) {
  return api.put(`/thread-pools/${poolName}`, { corePoolSize, maxPoolSize })
}

/**
 * 分页查询批处理任务
 */
export function getRecentTasks(params = {}) {
  return api.get('/tasks/recent', { params: { page: params.page || 1, size: params.size || 20 } })
}

/**
 * 查询任务详情
 */
export function getTaskDetail(taskId) {
  return api.get(`/tasks/${taskId}`)
}

/**
 * 分页查询错误日志
 */
export function listErrorLogs(page = 1, size = 20, retryStatus = '') {
  const params = { page, size }
  if (retryStatus) params.retryStatus = retryStatus
  return api.get('/error-logs', { params })
}

/**
 * 重试单个错误日志
 */
export function retryErrorLog(id) {
  return api.post(`/error-logs/${id}/retry`)
}

/**
 * 重试任务中所有错误
 */
export function retryTaskErrors(taskId) {
  return api.post(`/tasks/${taskId}/retry-all`)
}

/**
 * 查询流程节点
 */
export function getFlowNodes(params) {
  return api.get('/flow-nodes', { params })
}

/**
 * AI 智能对话
 */
export function sendChatMessage(analysisId, message, history = '[]') {
  return api.post('/chat', { analysisId, message, history })
}

export default api

/**
 * 获取 SQLGlot Sidecar 连接状态
 * 返回：{ enabled, connected, version, dialectCount, latencyMs }
 */
export function getSidecarStatus() {
  return api.get('/parser/sidecar-status')
}
