import axios from 'axios'
import { ElMessage } from 'element-plus'

const aiApi = axios.create({
  baseURL: '/api/v1/ai',
  timeout: 60000
})

// 响应拦截器：统一解包 Result 结构
aiApi.interceptors.response.use(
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
  (error) => {
    if (error.response) {
      const msg = error.response.data?.message || ''
      ElMessage.error(msg || `请求失败 (${error.response.status})`)
    } else {
      ElMessage.error('网络错误，请检查连接')
    }
    return Promise.reject(error)
  }
)

// ========== 智能表识别 ==========

/**
 * 对分析记录执行智能表识别——发现未知表并生成 AI schema 建议
 */
export function suggestSchema(analysisId) {
  return aiApi.get(`/analyses/${analysisId}/suggest-schema`)
}

/**
 * 确认 schema 建议并创建基线元数据
 */
export function confirmSchema(analysisId, tableName, schemaJson) {
  return aiApi.post('/metadata/confirm-schema', { analysisId, tableName, schemaJson })
}

/**
 * 忽略 schema 建议
 */
export function ignoreSchema(analysisId, tableName) {
  return aiApi.post('/metadata/ignore-schema', { analysisId, tableName })
}

// ========== MCP 管理 ==========

/**
 * 获取 MCP Server 状态（运行状态 + Tool 列表）
 */
export function getMcpStatus() {
  return aiApi.get('/mcp/status')
}

/**
 * 更新 MCP Tool 配置
 */
export function updateMcpConfig(toolName, enabled) {
  return aiApi.put('/mcp/config', { toolName, enabled })
}

// ========== 实时血缘 ==========

/**
 * 获取实时血缘统计
 */
export function getRealtimeStats() {
  return aiApi.get('/realtime/stats')
}

/**
 * 分页查询实时 SQL 流
 */
export function getRealtimeSqlStream(params) {
  return aiApi.get('/realtime/sql-stream', { params })
}

// ========== AI 自动修复 ==========

/**
 * 分页查询 CONFLICT 记录
 */
export function listConflicts(params) {
  return aiApi.get('/conflicts', { params })
}

/**
 * AI 分析并生成修复建议
 */
export function analyzeConflict(id) {
  return aiApi.post(`/conflicts/${id}/analyze`)
}

/**
 * 采纳修复建议
 */
export function applyConflictFix(id) {
  return aiApi.post(`/conflicts/${id}/apply`)
}

/**
 * 拒绝修复建议
 */
export function rejectConflictFix(id) {
  return aiApi.post(`/conflicts/${id}/reject`)
}

export default aiApi
