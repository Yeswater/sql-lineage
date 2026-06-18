import axios from 'axios'
import { ElMessage } from 'element-plus'

const api = axios.create({
  baseURL: '/api/v1/datasources',
  timeout: 30000
})

api.interceptors.response.use(
  (response) => {
    const data = response.data
    if (data && typeof data === 'object' && 'code' in data) {
      if (data.code !== 200) {
        ElMessage.error(data.message || '请求失败')
        return Promise.reject(new Error(data.message))
      }
      response.data = data.data
    }
    return response
  },
  (error) => Promise.reject(error)
)

export function listDatasources() { return api.get('/') }
export function getDatasource(id) { return api.get(`/${id}`) }
export function createDatasource(dto) { return api.post('/', dto) }
export function updateDatasource(id, dto) { return api.put(`/${id}`, dto) }
export function deleteDatasource(id) { return api.delete(`/${id}`) }

export default api
