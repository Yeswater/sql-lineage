/**
 * 前端 API 共享类型定义
 */

/** 批量分析响应 */
export interface BatchAnalyzeResponse {
  taskId: string
  totalCount: number
  status: string
}

/** SQL 文件导入响应 */
export interface SqlFileImportResponse {
  taskId: string
  totalStatements: number
  fileName: string
  message?: string
}

/** 任务实体摘要 */
export interface AnalysisTaskSummary {
  taskId: string
  taskName?: string
  totalCount: number
  successCount: number
  failedCount: number
  skippedCount: number
  taskStatus: string
}

/** 任务详情响应 */
export interface TaskDetailResponse {
  task: AnalysisTaskSummary
  errors: unknown[]
  flowNodes: unknown[]
}

/** 数据源同步结果 */
export interface DatasourceSyncResult {
  datasourceId: number
  datasourceName: string
  syncedTables: number
  unchangedTables: number
  failedTables: number
  durationMs: number
}

/** WebSocket 事件信封 */
export interface WsEventEnvelope<T = unknown> {
  type: 'health' | 'notification' | 'import-progress' | 'flow-node-update'
  payload: T
}

/** 流程节点 WebSocket 推送载荷 */
export interface FlowNodeUpdatePayload {
  taskId: string
  node: Record<string, unknown>
}

/** 导入进度推送载荷 */
export interface ImportProgressPayload {
  taskId: string
  taskStatus: string
  totalCount: number
  successCount: number
  failedCount: number
  skippedCount: number
  percent: number
}

/** 系统健康摘要（StatusBar） */
export interface HealthStatus {
  sidecar: { online: boolean; latency: number }
  mcp: { online: boolean; toolCount: number }
  mq: { online: boolean; lastConnected: string | null }
  db: { online: boolean; poolActive: number; poolMax: number }
  pendingReview: number
  pendingRetry: number
  queueBacklog: number
}
