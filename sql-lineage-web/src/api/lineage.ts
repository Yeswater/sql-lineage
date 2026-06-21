import api, { attachAuthBearer, attachHttpErrorHandler } from './request'
import axios from 'axios'

/**
 * 导出专用 axios 实例（不经过 JSON 解包拦截器，直接返回原始响应）
 * 用于文件下载（blob）等场景，避免拦截器破坏二进制数据
 */
const exportApi = axios.create({
  baseURL: '/api/v1/sqllineage',
  timeout: 60000
})
attachAuthBearer(exportApi)
attachHttpErrorHandler(exportApi)

// ---------- 统一血缘浏览（替代 impactApi + traceApi）----------

/** 统一血缘分析（上下游查询合并） */
export function analyzeLineage(tableName: string, direction = 'both', depth = 10) {
  return api.get('/sqllineage/browse', {
    params: { tableName, direction, depth }
  })
}

/** 单表影响分析（保留兼容） */
export function getImpactAnalysis(tableName: string, depth = 10) {
  return analyzeLineage(tableName, 'downstream', depth)
}

/** 单表溯源分析（保留兼容） */
export function getTraceAnalysis(tableName: string, depth = 10) {
  return analyzeLineage(tableName, 'upstream', depth)
}

/** 影响分析（兼容旧调用方） */
export function analyzeImpact(tableName: string, depth = 10) {
  return analyzeLineage(tableName, 'downstream', depth)
}

/** 溯源分析（兼容旧调用方） */
export function analyzeTrace(tableName: string, depth = 10) {
  return analyzeLineage(tableName, 'upstream', depth)
}

// ---------- 分析记录 ----------

/** 分页查询分析列表 */
export function listAnalyses(page = 1, size = 20, filters: Record<string, string> = {}) {
  const params: Record<string, string | number> = { page, size }
  if (filters.keyword) params.keyword = filters.keyword
  if (filters.taskId) params.taskId = filters.taskId
  if (filters.confidence) params.confidence = filters.confidence
  if (filters.parseSource) params.parseSource = filters.parseSource
  if (filters.sqlType) params.sqlType = filters.sqlType
  if (filters.fixAction) params.fixAction = filters.fixAction
  if (filters.today === '1' || filters.today === 'true') params.today = true
  return api.get('/sqllineage/analyses', { params })
}

/** 查询分析详情 */
export function getAnalysisDetail(id: number | string) {
  return api.get(`/sqllineage/analyses/${id}`)
}

/** 删除分析记录 */
export function deleteAnalysis(id: number | string) {
  return api.delete(`/sqllineage/analyses/${id}`)
}

/** SQL 文本分析 */
export function analyzeSql(sqlText: string) {
  return api.post('/sqllineage/analyze/sql', sqlText, {
    headers: { 'Content-Type': 'text/plain' }
  })
}

/** 获取工作台统计数据 */
export function getDashboardStats() {
  return api.get('/sqllineage/dashboard/stats')
}

/** 提交分析请求 */
export function analyzeRequest(request: Record<string, unknown>) {
  return api.post('/sqllineage/analyze', request)
}

/** 批量 SQL 血缘分析（异步，返回 taskId） */
export function batchAnalyze(sqlTexts: string[], taskName?: string) {
  return api.post('/sqllineage/analyze/batch', { sqlTexts, taskName })
}

/** 分析存储过程 */
export function analyzeProcedure(procedureText: string) {
  return api.post('/sqllineage/analyze/procedure', procedureText, {
    headers: { 'Content-Type': 'text/plain' }
  })
}

// ---------- 集成 API（Excel/SQL/JSON 导入）----------

const integrationApi = axios.create({
  baseURL: '/api/v1/integration',
  timeout: 120000
})
attachAuthBearer(integrationApi)

integrationApi.interceptors.response.use(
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
  (error) => Promise.reject(error)
)
attachHttpErrorHandler(integrationApi)

/** 上传 Excel 并执行全链路分析 */
export function importExcelLineage(file: File, tableName = 'import_table', sheetName = '', sheetIndex: number | null = null) {
  const formData = new FormData()
  formData.append('file', file)
  if (tableName) formData.append('tableName', tableName)
  if (sheetName) formData.append('sheetName', sheetName)
  if (sheetIndex !== null) formData.append('sheetIndex', String(sheetIndex))
  return integrationApi.post('/excel-lineage', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/** 发现 JSON 文件中的可用数据结构 */
export function discoverJsonStructure(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return integrationApi.post('/json-structure', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/** 上传 JSON 并执行全链路分析 */
export function importJsonLineage(file: File, jsonPath: string, tableName = 'import_table', sqlTextField = '') {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('jsonPath', jsonPath)
  if (tableName) formData.append('tableName', tableName)
  if (sqlTextField) formData.append('sqlTextField', sqlTextField)
  return integrationApi.post('/json-lineage', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/** 上传 SQL 文件并执行全链路分析 */
export async function importSqlFile(file: File, enableAi = true) {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('enableAi', String(enableAi))
  const res = await integrationApi.post('/sql-file', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  return res.data
}

// ---------- 审计报告导出 ----------

/** 导出审计报告（XLSX），返回原始 blob 响应 */
export function exportAuditReport(analysisId: number | string) {
  return exportApi.get(`/analyses/${analysisId}/audit-report`, {
    responseType: 'blob'
  })
}
