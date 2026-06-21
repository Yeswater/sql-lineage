import axios, {
  type AxiosInstance,
  type AxiosRequestConfig,
  type InternalAxiosRequestConfig
} from 'axios'
import { ElMessage } from 'element-plus'

export const TOKEN_KEY = 'token'

/** 为 axios 实例附加 Bearer Token 请求拦截 */
export function attachAuthBearer(instance: AxiosInstance): void {
  instance.interceptors.request.use((config: InternalAxiosRequestConfig) => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  })
}

/** 统一 HTTP 错误提示（401 跳转登录，403 权限不足） */
export function attachHttpErrorHandler(instance: AxiosInstance): void {
  instance.interceptors.response.use(
    (response) => response,
    (error) => {
      if (error.code === 'ECONNABORTED') {
        ElMessage.error('请求超时，请检查网络或后端服务')
      } else if (error.response) {
        const status = error.response.status as number
        const msg = error.response.data?.message || ''
        if (status === 401) {
          localStorage.removeItem(TOKEN_KEY)
          if (!window.location.pathname.startsWith('/login')) {
            window.location.href = '/login'
          }
        } else if (status === 403) {
          ElMessage.error(msg || '没有权限访问该资源')
        } else if (status >= 500) {
          ElMessage.error('服务器内部错误，请稍后重试')
        } else if (status === 404) {
          ElMessage.error('请求的资源不存在')
        } else {
          ElMessage.error(msg || `请求失败 (${status})`)
        }
      } else {
        ElMessage.error('网络错误，请检查连接')
      }
      return Promise.reject(error)
    }
  )
}

/** 解包 Result 后的 API 客户端类型 */
export interface ApiClient {
  get<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>
  post<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>
  put<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>
  delete<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>
}

const rawApi = axios.create({
  baseURL: '/api/v1',
  timeout: 30000,
  headers: { 'Content-Type': 'application/json' }
})

attachAuthBearer(rawApi)

rawApi.interceptors.response.use(
  (response): any => {
    const result = response.data as { code?: number; data?: unknown; message?: string }
    if (result.code === 200 || result.code === 0) {
      return result.data
    }
    ElMessage.error(result.message || '请求失败')
    return Promise.reject(new Error(result.message))
  },
  (error) => {
    if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请检查网络或后端服务')
    } else if (error.response) {
      const status = error.response.status as number
      const msg = error.response.data?.message || ''
      if (status === 401) {
        localStorage.removeItem(TOKEN_KEY)
        if (!window.location.pathname.startsWith('/login')) {
          window.location.href = '/login'
        }
        return Promise.reject(error)
      }
      if (status >= 500) {
        ElMessage.error('服务器内部错误，请稍后重试')
      } else if (status === 404) {
        ElMessage.error('请求的资源不存在')
      } else if (status === 413) {
        ElMessage.error('文件大小超出限制')
      } else if (status === 429) {
        ElMessage.error('请求过于频繁，请稍后再试')
      } else if (status === 403) {
        ElMessage.error(msg || '没有权限访问该资源')
      } else {
        ElMessage.error(msg || `请求失败 (${status})`)
      }
    } else {
      ElMessage.error('网络错误，请检查连接')
    }
    return Promise.reject(error)
  }
)

const api = rawApi as unknown as ApiClient

export default api
