import api from './request'

// ========== AI 智能对话（迁移自 system.js）==========

/** 发送 AI 聊天消息（替代原 system/chat） */
export function sendChatMessage(analysisId, message, history = '[]') {
  return api.post('/ai/chat', { analysisId, message, history })
}

// ========== 智能表识别 ==========

/** 对分析记录执行智能表识别 */
export function suggestSchema(analysisId) {
  return api.get(`/ai/analyses/${analysisId}/suggest-schema`)
}

/** 确认 schema 建议并创建基线元数据 */
export function confirmSchema(analysisId, tableName, schemaJson) {
  return api.post('/ai/metadata/confirm-schema', { analysisId, tableName, schemaJson })
}

/** 忽略 schema 建议 */
export function ignoreSchema(analysisId, tableName) {
  return api.post('/ai/metadata/ignore-schema', { analysisId, tableName })
}

// ========== MCP 管理 ==========

/** 获取 MCP Server 状态 */
export function getMcpStatus() {
  return api.get('/ai/mcp/status')
}

/** 更新 MCP Tool 配置 */
export function updateMcpConfig(toolName, enabled) {
  return api.put('/ai/mcp/config', { toolName, enabled })
}

// ========== 实时血缘 ==========

/** 获取实时血缘统计 */
export function getRealtimeStats() {
  return api.get('/ai/realtime/stats')
}

/** 分页查询实时 SQL 流 */
export function getRealtimeSqlStream(params) {
  return api.get('/ai/realtime/sql-stream', { params })
}

/** 获取实时数据流图（聚合最近事件的 nodes/relations） */
export function getRealtimeFlowGraph(params = {}) {
  return api.get('/ai/realtime/flow-graph', { params })
}

// ========== AI 自动修复 ==========

/** 分页查询 CONFLICT 记录 */
export function listConflicts(params) {
  return api.get('/ai/conflicts', { params })
}

/** AI 分析并生成修复建议 */
export function analyzeConflict(id) {
  return api.post(`/ai/conflicts/${id}/analyze`)
}

/** 采纳修复建议 */
export function applyConflictFix(id) {
  return api.post(`/ai/conflicts/${id}/apply`)
}

/** 拒绝修复建议 */
export function rejectConflictFix(id) {
  return api.post(`/ai/conflicts/${id}/reject`)
}

export default api
