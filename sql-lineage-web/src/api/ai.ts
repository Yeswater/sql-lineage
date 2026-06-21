import api from './request'

/** AI 模型配置 */
export interface AiModel {
  id?: number
  modelName: string
  provider?: string
  baseUrl?: string
  modelCode?: string
  temperature?: number
  maxTokens?: number
  status?: string
  remark?: string
}

/** 分页查询 AI 模型 */
export function listAiModelsPage(params: {
  pageNum?: number
  pageSize?: number
  keyword?: string
  status?: string
} = {}) {
  return api.get<{ records: AiModel[]; total: number }>('/ai/models', { params })
}

/** 可用模型列表 */
export function listActiveAiModels() {
  return api.get<AiModel[]>('/ai/models/active')
}

export function getAiModel(id: number) {
  return api.get<AiModel>(`/ai/models/${id}`)
}

export function bindAiModelScenarios(id: number, scenarios: string[]) {
  return api.put(`/ai/models/${id}/scenarios`, scenarios)
}

export function getAiModelScenarios(id: number) {
  return api.get<string[]>(`/ai/models/${id}/scenarios`)
}

export function testAiModel(id: number) {
  return api.post<string>(`/ai/models/${id}/test`)
}

export function createAiModel(data: AiModel & { apiKey?: string }) {
  return api.post<AiModel>('/ai/models', data)
}

export function updateAiModel(id: number, data: AiModel & { apiKey?: string }) {
  return api.put<AiModel>(`/ai/models/${id}`, data)
}

export function deleteAiModel(id: number) {
  return api.delete<void>(`/ai/models/${id}`)
}

/** 对话会话 */
export interface ChatSession {
  id: number
  title: string
  analysisId?: number
  modelId?: number
}

/** 会话消息（含 Tool 元数据） */
export interface ChatMessageRow {
  id?: number
  role: string
  content: string
  toolCalls?: ChatToolCall[]
  taskId?: string
}

export function listChatSessions() {
  return api.get<ChatSession[]>('/ai/chat/sessions')
}

export function createChatSession(payload: { title?: string; analysisId?: number; modelId?: number }) {
  return api.post<ChatSession>('/ai/chat/sessions', payload)
}

export function listChatMessages(sessionId: number) {
  return api.get<ChatMessageRow[]>(`/ai/chat/sessions/${sessionId}/messages`)
}

export function deleteChatSession(sessionId: number) {
  return api.delete(`/ai/chat/sessions/${sessionId}`)
}

/** AI 对话回复 */
export interface ChatReply {
  reply: string
  toolCalls?: ChatToolCall[]
}

/** Chat Tool 调用记录 */
export interface ChatToolCall {
  toolName: string
  toolLabel: string
  parametersSummary: string
  resultSummary: string
  linkPath?: string
}

/** 发送 AI 聊天消息（同步，兼容降级） */
export function sendChatMessage(
  analysisId: number | string | null,
  message: string,
  history = '[]',
  sessionId?: number | null,
  modelId?: number | null,
  sceneMode?: string | null
) {
  return api.post<ChatReply>('/ai/chat', {
    analysisId,
    message,
    history,
    sessionId,
    modelId,
    sceneMode
  })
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

/** 血缘叙事方向 */
export const LineageNarrativeDirection = {
  UP: 'UP',
  DOWN: 'DOWN'
} as const
export type LineageNarrativeDirection = (typeof LineageNarrativeDirection)[keyof typeof LineageNarrativeDirection]

/** 血缘叙事报告 */
export interface LineageNarrative {
  title: string
  paragraphs: string[]
  highlightNodes: string[]
  truncated?: boolean
  truncateHint?: string
}

export function generateLineageNarrative(payload: {
  tableName: string
  direction?: LineageNarrativeDirection
  maxDepth?: number
}) {
  return api.post<LineageNarrative>('/ai/lineage/narrative', payload)
}

/** 审核 Copilot 建议结论 */
export const AuditCopilotSuggestion = {
  APPROVE: 'APPROVE',
  REJECT: 'REJECT',
  REVIEW: 'REVIEW'
} as const
export type AuditCopilotSuggestion = (typeof AuditCopilotSuggestion)[keyof typeof AuditCopilotSuggestion]

export interface AuditCopilotResult {
  conflictSummary: string
  suggestion: AuditCopilotSuggestion
  reasons: string[]
  citations: string[]
}

export function fetchAuditCopilot(analysisId: number | string) {
  return api.post<AuditCopilotResult>('/ai/audit/copilot', { analysisId })
}

/** 双分析对比解读 */
export interface CompareInterpretResult {
  summary: string
  added: string[]
  removed: string[]
  riskNotes: string[]
}

export function interpretLineageCompare(leftAnalysisId: number | string, rightAnalysisId: number | string) {
  return api.post<CompareInterpretResult>('/ai/lineage/compare/interpret', { leftAnalysisId, rightAnalysisId })
}

/** 导入预检问题级别 */
export const ImportPreflightIssueLevel = {
  INFO: 'INFO',
  WARN: 'WARN',
  ERROR: 'ERROR'
} as const
export type ImportPreflightIssueLevel = (typeof ImportPreflightIssueLevel)[keyof typeof ImportPreflightIssueLevel]

export interface ImportPreflightIssue {
  level: ImportPreflightIssueLevel
  message: string
}

export interface ImportPreflightResult {
  dialectGuess: string
  estimatedStatements: number
  recommendation: string
  issues: ImportPreflightIssue[]
}

export function importPreflight(payload: { fileName?: string; content: string; strictMode?: boolean }) {
  return api.post<ImportPreflightResult>('/ai/import/preflight', payload)
}

/** 洞察严重级别 */
export const InsightSeverity = {
  INFO: 'INFO',
  WARN: 'WARN',
  CRITICAL: 'CRITICAL'
} as const
export type InsightSeverity = (typeof InsightSeverity)[keyof typeof InsightSeverity]

export interface InsightItem {
  severity: InsightSeverity
  title: string
  detail: string
  actionLink?: string
}

export function listInsights(context: string) {
  return api.get<InsightItem[]>('/ai/insights', { params: { context } })
}

export interface OpsDiagnoseResult {
  rootCauseGuess: string
  steps: string[]
  relatedMetrics: string[]
}

export function opsDiagnose(payload: { errorLogId?: number; taskId?: string }) {
  return api.post<OpsDiagnoseResult>('/ai/ops/diagnose', payload)
}

export interface ToolDefinition {
  name: string
  description: string
  parameters?: Record<string, unknown>
}

export interface ToolManifest {
  tools: ToolDefinition[]
}

export function getToolManifest() {
  return api.get<ToolManifest>('/ai/tools/manifest')
}

/** 知识片段范围 */
export const KnowledgeScope = {
  CHAT: 'CHAT',
  LINEAGE: 'LINEAGE',
  AUDIT: 'AUDIT'
} as const
export type KnowledgeScope = (typeof KnowledgeScope)[keyof typeof KnowledgeScope]

export interface KnowledgeChunk {
  id?: number
  title: string
  content: string
  tags?: string
  scope?: KnowledgeScope
  createdAt?: string
  updatedAt?: string
}

export function listKnowledgeChunks() {
  return api.get<KnowledgeChunk[]>('/ai/knowledge/chunks')
}

export function createKnowledgeChunk(payload: Omit<KnowledgeChunk, 'id'>) {
  return api.post<KnowledgeChunk>('/ai/knowledge/chunks', payload)
}

export function updateKnowledgeChunk(id: number, payload: Omit<KnowledgeChunk, 'id'>) {
  return api.put<KnowledgeChunk>(`/ai/knowledge/chunks/${id}`, payload)
}

export function deleteKnowledgeChunk(id: number) {
  return api.delete(`/ai/knowledge/chunks/${id}`)
}

export function retrieveTestKnowledge(query: string, topK = 3) {
  return api.post<{ query: string; hits: KnowledgeChunk[] }>('/ai/knowledge/retrieve-test', { query, topK })
}

export default api
