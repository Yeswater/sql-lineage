/** AI 模型状态（与后端 CommonStatus / 实体 status 对齐） */
export const AiModelStatus = {
  /** 启用 */
  ACTIVE: 'ACTIVE',
  /** 停用 */
  DISABLED: 'DISABLED'
} as const

export type AiModelStatus = (typeof AiModelStatus)[keyof typeof AiModelStatus]
