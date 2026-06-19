import api from './request'

/**
 * 全局搜索
 * @param {{ q: string, type?: string, page?: number, size?: number }} params
 * @returns {Promise<{tables: Array, analyses: Array, total: number}>}
 */
export function search(params) {
  return api.get('/search', { params })
}
