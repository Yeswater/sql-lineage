import api from './request'

export interface SystemConfigItem {
  configKey: string
  configValue: string
  valueType: string
  label: string
  description: string
  category: string
}

/** 获取系统配置列表 */
export function listSystemConfig() {
  return api.get<SystemConfigItem[]>('/system/config')
}

/** 批量更新系统配置 */
export function updateSystemConfig(items: Array<{ configKey: string; configValue: string }>) {
  return api.put('/system/config', items)
}

/** 获取 MCP 接入文档 Markdown */
export function getMcpIntegrationDoc() {
  return api.get<string>('/system/docs/mcp-integration')
}

/** 获取置信度打分说明 Markdown */
export function getConfidenceScoringDoc() {
  return api.get<string>('/system/docs/confidence-scoring')
}

/** 列出批次任务下的 SQL 子任务 */
export function listSubTasks(taskId: string) {
  return api.get(`/system/tasks/${taskId}/sub-tasks`)
}
