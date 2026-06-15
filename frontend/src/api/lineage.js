import axios from 'axios'
import { ElMessage } from 'element-plus'

const api = axios.create({
  baseURL: '/api/v1/sqllineage',
  timeout: 120000
})

// 响应拦截器：统一解包 Result 结构，错误统一提示
api.interceptors.response.use(
  (response) => {
    const data = response.data
    // 兼容老接口直接返回数组/对象
    if (data && typeof data === 'object' && 'code' in data) {
      if (data.code !== 200) {
        ElMessage.error(data.message || '请求失败')
        return Promise.reject(new Error(data.message))
      }
      // 自动解包，返回 data.data
      response.data = data.data
    }
    return response
  },
  (error) => {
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

export function listAnalyses(page = 0, size = 20) {
  return api.get('/analyses', { params: { page, size } })
}

export function getAnalysisDetail(id) {
  return api.get(`/analyses/${id}`)
}

export function deleteAnalysis(id) {
  return api.delete(`/analyses/${id}`)
}

export function analyzeSql(sqlText) {
  return api.post('/analyze/sql', sqlText, {
    headers: { 'Content-Type': 'text/plain' }
  })
}

export function analyzeRequest(request) {
  return api.post('/analyze', request)
}
