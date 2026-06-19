import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * 导出专用 axios 实例（不经过 JSON 解包拦截器，直接返回原始响应）
 * 用于文件下载（blob）等场景，避免拦截器破坏二进制数据
 */
const exportApi = axios.create({
  baseURL: '/api/v1/sqllineage',
  timeout: 60000
})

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

/**
 * 获取工作台统计数据
 */
export function getDashboardStats() {
  return api.get('/dashboard/stats')
}

export function analyzeRequest(request) {
  return api.post('/analyze', request)
}

// ---------- 集成 API（Excel 导入 → SQL → 血缘分析）----------

const integrationApi = axios.create({
  baseURL: '/api/v1/integration',
  timeout: 120000
})

// 同样添加解包拦截器
integrationApi.interceptors.response.use(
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
  (error) => { return Promise.reject(error) }
)

/**
 * 上传 Excel 并执行全链路：解析 → SQL 生成 → 血缘分析
 */
export function importExcelLineage(file, tableName = 'import_table', sheetName = '', sheetIndex = null) {
  const formData = new FormData()
  formData.append('file', file)
  if (tableName) formData.append('tableName', tableName)
  if (sheetName) formData.append('sheetName', sheetName)
  if (sheetIndex !== null) formData.append('sheetIndex', sheetIndex)
  return integrationApi.post('/excel-lineage', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

// ---------- JSON 导入 API ----------

/**
 * 发现 JSON 文件中的可用数据结构
 * 上传 JSON 后返回树形路径列表，用于前端路径选择器
 */
export function discoverJsonStructure(file) {
  const formData = new FormData()
  formData.append('file', file)
  return integrationApi.post('/json-structure', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/**
 * 上传 JSON 并执行全链路：解析 → SQL 生成 → 血缘分析
 * @param {File} file - JSON 文件
 * @param {string} jsonPath - 数据路径（如 "$.sql_scripts"）
 * @param {string} tableName - 目标表名
 * @param {string} sqlTextField - SQL 文本字段名（可选，设置后启用 SQL 提取模式）
 */
export function importJsonLineage(file, jsonPath, tableName = 'import_table', sqlTextField = '') {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('jsonPath', jsonPath)
  if (tableName) formData.append('tableName', tableName)
  if (sqlTextField) formData.append('sqlTextField', sqlTextField)
  return integrationApi.post('/json-lineage', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

// ---------- 错误日志 API ----------

const errorApi = axios.create({
  baseURL: '/api/v1/sqllineage/errors',
  timeout: 120000
})

errorApi.interceptors.response.use(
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
  (error) => { return Promise.reject(error) }
)

/** 分页查询错误日志 */
export function listErrorLogs(page = 0, size = 20, retryStatus = '') {
  const params = { page, size }
  if (retryStatus) params.retryStatus = retryStatus
  return errorApi.get('/', { params })
}

/** 查询单个错误日志详情 */
export function getErrorLog(id) {
  return errorApi.get(`/${id}`)
}

/** 重试单个错误日志 */
export function retryErrorLog(id) {
  return errorApi.post(`/${id}/retry`)
}

/** 批量重试所有 PENDING 状态的错误日志 */
export function batchRetryErrorLogs() {
  return errorApi.post('/batch-retry')
}

/** 删除错误日志 */
export function deleteErrorLog(id) {
  return errorApi.delete(`/${id}`)
}

// ---------- 线程池监控 API ----------

const threadPoolApi = axios.create({
  baseURL: '/api/v1/sqllineage/thread-pool',
  timeout: 10000
})

threadPoolApi.interceptors.response.use(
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
  (error) => { return Promise.reject(error) }
)

/** 获取线程池运行状态 */
export function getThreadPoolStatus() {
  return threadPoolApi.get('/status')
}

// ========== 影响分析 API ==========
const impactApi = axios.create({
  baseURL: '/api/v1/impact',
  timeout: 30000
})

impactApi.interceptors.response.use(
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
  (error) => { return Promise.reject(error) }
)

/**
 * 影响分析：查询指定表的下游影响范围
 * @param {string} tableName - 表名
 * @param {number} depth - 分析深度（默认 10）
 */
export function analyzeImpact(tableName, depth = 10) {
  return impactApi.get('/analyze', { params: { tableName, depth } })
}

// ========== 溯源分析 API ==========
const traceApi = axios.create({
  baseURL: '/api/v1/trace',
  timeout: 30000
})

traceApi.interceptors.response.use(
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
  (error) => { return Promise.reject(error) }
)

/**
 * 溯源分析：查询指定表的上游来源
 * @param {string} tableName - 表名
 * @param {number} depth - 分析深度（默认 10）
 */
export function analyzeTrace(tableName, depth = 10) {
  return traceApi.get('/analyze', { params: { tableName, depth } })
}

// ========== SQL 文件导入 API（复用 integrationApi）==========

/**
 * 上传 SQL 文件并执行全链路：解析 → 血缘分析
 * @param {File} file - .sql 文件
 * @param {boolean} enableAi - 是否启用 AI 增强
 */
export function importSqlFile(file, enableAi = true) {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('enableAi', enableAi)
  return integrationApi.post('/sql-file', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

// ========== 审计报告导出 API ==========

/**
 * 导出审计报告（XLSX）
 * 使用独立的 exportApi 实例，不经过 JSON 解包拦截器，直接返回原始 blob 响应
 * @param {string|number} analysisId - 分析 ID
 * @returns {Promise<AxiosResponse>} 原始响应对象，含二进制数据
 */
export function exportAuditReport(analysisId) {
  return exportApi.get(`/analyses/${analysisId}/audit-report`, {
    responseType: 'blob'
  })
}

// ========== 存储过程分析 API ==========

/**
 * 分析存储过程血缘——提取存储过程中的内部 SQL 并逐一进行血缘分析
 * @param {string} procedureText - 存储过程文本
 * @returns {Promise} 存储过程血缘分析结果
 */
export function analyzeProcedure(procedureText) {
  return api.post('/analyze/procedure', procedureText, {
    headers: { 'Content-Type': 'text/plain' }
  })
}
