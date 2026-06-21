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

/** Prompt 评测用例 */
export interface PromptEvalCase {
  id?: number
  promptKey?: string
  caseName: string
  inputText: string
  expectKeywords?: string
  builtin?: boolean
  createdAt?: string
}

export interface PromptEvalCaseResult {
  caseId?: number
  caseName: string
  passed: boolean
  outputPreview?: string
  failReason?: string
  durationMs?: number
}

export interface PromptEvalRun {
  id?: number
  promptKey?: string
  passedCount: number
  totalCount: number
  durationMs?: number
  modelLabel?: string
  caseResults?: PromptEvalCaseResult[]
  triggeredBy?: string
  createdAt?: string
}

export function listPromptEvalCases(key: string) {
  return api.get<PromptEvalCase[]>(`/prompts/${encodeURIComponent(key)}/eval/cases`)
}

export function createPromptEvalCase(key: string, payload: Omit<PromptEvalCase, 'id' | 'promptKey' | 'builtin'>) {
  return api.post<PromptEvalCase>(`/prompts/${encodeURIComponent(key)}/eval/cases`, payload)
}

export function updatePromptEvalCase(key: string, caseId: number, payload: Omit<PromptEvalCase, 'id' | 'promptKey' | 'builtin'>) {
  return api.put<PromptEvalCase>(`/prompts/${encodeURIComponent(key)}/eval/cases/${caseId}`, payload)
}

export function deletePromptEvalCase(key: string, caseId: number) {
  return api.delete(`/prompts/${encodeURIComponent(key)}/eval/cases/${caseId}`)
}

export function runPromptEval(key: string) {
  return api.post<PromptEvalRun>(`/prompts/${encodeURIComponent(key)}/eval/run`)
}

export function listPromptEvalRuns(key: string) {
  return api.get<PromptEvalRun[]>(`/prompts/${encodeURIComponent(key)}/eval/runs`)
}
