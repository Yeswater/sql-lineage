import api from './request'

/** Prompt 模板 */
export interface PromptTemplate {
  promptKey: string
  label: string
  content: string
  version: string
  status: string
  updatedBy?: string
  updatedAt?: string
}

export interface PromptTemplateListResponse {
  templates: PromptTemplate[]
}

export interface PromptTemplateUpdatePayload {
  content: string
  version?: string
  status?: string
}

/** 列出全部 Prompt 模板 */
export function listPromptTemplates() {
  return api.get<PromptTemplateListResponse>('/prompts')
}

/** 获取单个 Prompt 模板 */
export function getPromptTemplate(key: string) {
  return api.get<PromptTemplate>(`/prompts/${encodeURIComponent(key)}`)
}

/** 更新 Prompt 模板（管理员） */
export function updatePromptTemplate(key: string, payload: PromptTemplateUpdatePayload) {
  return api.put<PromptTemplate>(`/prompts/${encodeURIComponent(key)}`, payload)
}
