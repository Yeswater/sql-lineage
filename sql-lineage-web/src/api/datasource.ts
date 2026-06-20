import api from './request'
import type { DatasourceSyncResult } from './types'

/** 查询数据源列表 */
export function listDatasources() {
  return api.get('/datasources')
}

/** 查询单个数据源 */
export function getDatasource(id: number | string) {
  return api.get(`/datasources/${id}`)
}

/** 创建数据源 */
export function createDatasource(dto: Record<string, unknown>) {
  return api.post('/datasources', dto)
}

/** 更新数据源 */
export function updateDatasource(id: number | string, dto: Record<string, unknown>) {
  return api.put(`/datasources/${id}`, dto)
}

/** 删除数据源 */
export function deleteDatasource(id: number | string) {
  return api.delete(`/datasources/${id}`)
}

/** 手动同步数据源元数据 */
export function syncDatasourceMetadata(id: number | string) {
  return api.post<DatasourceSyncResult>(`/datasources/${id}/sync`)
}

/** 数据源 schema 列表 */
export function listDatasourceSchemas(id: number | string) {
  return api.get<string[]>(`/datasources/${id}/schemas`)
}

/** 数据源表列表 */
export function listDatasourceTables(id: number | string, schema?: string) {
  return api.get<string[]>(`/datasources/${id}/tables`, { params: schema ? { schema } : {} })
}

/** 数据源列列表 */
export function listDatasourceColumns(id: number | string, table: string, schema?: string) {
  return api.get<string[]>(`/datasources/${id}/columns`, { params: { table, schema: schema || undefined } })
}

export default api
