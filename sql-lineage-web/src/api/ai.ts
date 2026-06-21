import api from './request'

/** 发送 AI 聊天消息 */
export function sendChatMessage(analysisId: number | string, message: string, history = '[]') {
  return api.post('/ai/chat', { analysisId, message, history })
}

/**
 * 智能表识别与 schema 建议
 * @param analysisId 分析 ID
 * @param force false 读缓存不调 AI；true 强制重新建模
 */
export function suggestSchema(analysisId: number | string, force = false) {
  return api.get(`/ai/analyses/${analysisId}/suggest-schema`, { params: { force } })
}

export function confirmSchema(analysisId: number | string, tableName: string, schemaJson: unknown) {
  return api.post('/ai/metadata/confirm-schema', { analysisId, tableName, schemaJson })
}

export function ignoreSchema(analysisId: number | string, tableName: string) {
  return api.post('/ai/metadata/ignore-schema', { analysisId, tableName })
}

export function getMcpStatus() {
  return api.get('/ai/mcp/status')
}

export function updateMcpConfig(toolName: string, enabled: boolean) {
  return api.put('/ai/mcp/config', { toolName, enabled })
}

export function getRealtimeStats() {
  return api.get('/ai/realtime/stats')
}

export function getRealtimeSqlStream(params: Record<string, unknown>) {
  return api.get('/ai/realtime/sql-stream', { params })
}

export function getRealtimeFlowGraph(params: Record<string, unknown> = {}) {
  return api.get('/ai/realtime/flow-graph', { params })
}

export function listConflicts(params: Record<string, unknown>) {
  return api.get('/ai/conflicts', { params })
}

export function analyzeConflict(id: number | string) {
  return api.post(`/ai/conflicts/${id}/analyze`)
}

export function applyConflictFix(id: number | string) {
  return api.post(`/ai/conflicts/${id}/apply`)
}

export function rejectConflictFix(id: number | string) {
  return api.post(`/ai/conflicts/${id}/reject`)
}

/** 人工诊断冲突：PARSER / AI / REJECT */
export function manualResolveConflict(id: number | string, payload: { resolution: string; comment?: string }) {
  return api.post(`/ai/conflicts/${id}/manual-resolve`, payload)
}

/** AI 质量看板指标 */
export function getAiQualityMetrics() {
  return api.get('/ai/quality/metrics')
}

/** Prompt 版本列表（只读） */
export function listPromptVersions() {
  return api.get('/ai/prompts/versions')
}

export default api
