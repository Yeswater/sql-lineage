/** 工作区对话场景模式（与后端 ChatSceneMode 对齐） */
export const WorkspaceSceneMode = {
  CHAT: 'CHAT',
  ANALYZE_SQL: 'ANALYZE_SQL',
  TRACE: 'TRACE',
  IMPACT: 'IMPACT',
  REVIEW: 'REVIEW'
} as const

export type WorkspaceSceneMode = (typeof WorkspaceSceneMode)[keyof typeof WorkspaceSceneMode]

/** 场景模式展示项 */
export interface SceneModeOption {
  value: WorkspaceSceneMode
  label: string
  hint: string
}

export const SCENE_MODE_OPTIONS: SceneModeOption[] = [
  { value: WorkspaceSceneMode.CHAT, label: '问答', hint: '通用血缘问答' },
  { value: WorkspaceSceneMode.ANALYZE_SQL, label: '分析 SQL', hint: '提交异步血缘分析任务' },
  { value: WorkspaceSceneMode.TRACE, label: '溯源', hint: '上游数据来源解读' },
  { value: WorkspaceSceneMode.IMPACT, label: '影响', hint: '下游影响评估' },
  { value: WorkspaceSceneMode.REVIEW, label: '审查', hint: 'SQL 审查与优化建议' }
]

/** 快捷指令（左栏 / slash） */
export interface SlashCommand {
  command: string
  label: string
  mode: WorkspaceSceneMode
  template: string
}

export const WORKSPACE_SLASH_COMMANDS: SlashCommand[] = [
  { command: '/trace', label: '溯源', mode: WorkspaceSceneMode.TRACE, template: '请分析表 ' },
  { command: '/impact', label: '影响', mode: WorkspaceSceneMode.IMPACT, template: '请评估修改表 ' },
  { command: '/explain', label: '解释', mode: WorkspaceSceneMode.REVIEW, template: '请解释以下 SQL：\n' }
]

/**
 * 解析输入中的 slash 指令，返回模式与替换后文本
 */
export function applySlashCommand(text: string): { mode: WorkspaceSceneMode | null; text: string } {
  const trimmed = text.trim()
  for (const cmd of WORKSPACE_SLASH_COMMANDS) {
    if (trimmed.startsWith(cmd.command)) {
      const rest = trimmed.slice(cmd.command.length).trim()
      return {
        mode: cmd.mode,
        text: rest ? rest : cmd.template
      }
    }
  }
  return { mode: null, text: trimmed }
}

/**
 * 从文本解析 #analysisId 上下文绑定
 */
export function parseAnalysisMention(text: string): { analysisId: number | null; text: string } {
  const match = text.match(/#(\d+)/)
  if (!match) {
    return { analysisId: null, text }
  }
  const analysisId = Number(match[1])
  const cleaned = text.replace(/#\d+/g, '').replace(/\s+/g, ' ').trim()
  return { analysisId, text: cleaned }
}

/** 简易 SQL 检测（是否适合提交分析任务） */
export function looksLikeSql(text: string): boolean {
  const upper = text.trim().toUpperCase()
  return /^(SELECT|INSERT|UPDATE|DELETE|CREATE|WITH|MERGE|DROP)\b/.test(upper)
}
