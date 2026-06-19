import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * 统一 axios 基类
 * <p>
 * 所有 API 模块共享此实例，baseURL 统一为 /api/v1。
 * 响应拦截器自动解包 Result 结构的 data 字段，
 * 错误时统一 ElMessage 提示并 reject。
 */
const api = axios.create({
  baseURL: '/api/v1',
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' }
})

// 响应拦截器 — 统一解包 Result 结构
api.interceptors.response.use(
  response => {
    const result = response.data
    if (result.code === 200 || result.code === 0) {
      return result.data
    }
    ElMessage.error(result.message || '请求失败')
    return Promise.reject(new Error(result.message))
  },
  error => {
    if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请检查网络或后端服务')
    } else if (error.response) {
      const status = error.response.status
      const msg = error.response.data?.message || ''
      if (status >= 500) {
        ElMessage.error('服务器内部错误，请稍后重试')
      } else if (status === 404) {
        ElMessage.error('请求的资源不存在')
      } else if (status === 413) {
        ElMessage.error('文件大小超出限制')
      } else if (status === 429) {
        ElMessage.error('请求过于频繁，请稍后再试')
      } else {
        ElMessage.error(msg || `请求失败 (${status})`)
      }
    } else {
      ElMessage.error('网络错误，请检查连接')
    }
    return Promise.reject(error)
  }
)

export default api
