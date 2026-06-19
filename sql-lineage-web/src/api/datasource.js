import api from './request'

/** 查询数据源列表 */
export function listDatasources() { return api.get('/datasources') }

/** 查询单个数据源 */
export function getDatasource(id) { return api.get(`/datasources/${id}`) }

/** 创建数据源 */
export function createDatasource(dto) { return api.post('/datasources', dto) }

/** 更新数据源 */
export function updateDatasource(id, dto) { return api.put(`/datasources/${id}`, dto) }

/** 删除数据源 */
export function deleteDatasource(id) { return api.delete(`/datasources/${id}`) }

export default api
