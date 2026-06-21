/** AI 平台 Hub 页内 Tab 标识 */
export const AiPlatformTab = {
  /** 运行偏好：SQL 上限、Enter 发送等 */
  PREFERENCES: 'preferences',
  /** 模型资源 CRUD */
  MODELS: 'models',
  /** Prompt 工程台 */
  PROMPTS: 'prompts',
  /** RAG 知识库 */
  KNOWLEDGE: 'knowledge',
  /** MCP 工具开关 */
  MCP: 'mcp',
  /** AI 质量观测 */
  QUALITY: 'quality'
} as const

export type AiPlatformTab = (typeof AiPlatformTab)[keyof typeof AiPlatformTab]

/** Tab 默认项 */
export const AI_PLATFORM_TAB_DEFAULT: AiPlatformTab = AiPlatformTab.PREFERENCES

/** 全部 Tab 值集合（校验用） */
export const AI_PLATFORM_TAB_VALUES = new Set<string>(Object.values(AiPlatformTab))

/** Tab 展示文案 */
export const AI_PLATFORM_TAB_LABELS: Record<AiPlatformTab, string> = {
  [AiPlatformTab.PREFERENCES]: '运行偏好',
  [AiPlatformTab.MODELS]: '模型资源',
  [AiPlatformTab.PROMPTS]: 'Prompt',
  [AiPlatformTab.KNOWLEDGE]: '知识库',
  [AiPlatformTab.MCP]: 'MCP 工具',
  [AiPlatformTab.QUALITY]: '质量观测'
}

/**
 * 从 URL query 解析 Tab
 *
 * @param raw query.tab 原始值
 */
export function parseAiPlatformTab(raw: unknown): AiPlatformTab {
  if (typeof raw === 'string' && AI_PLATFORM_TAB_VALUES.has(raw)) {
    return raw as AiPlatformTab
  }
  return AI_PLATFORM_TAB_DEFAULT
}

/**
 * 构建带 Tab 的 query 对象
 *
 * @param tab 目标 Tab
 */
export function buildAiPlatformTabQuery(tab: AiPlatformTab): { tab: AiPlatformTab } {
  return { tab }
}
