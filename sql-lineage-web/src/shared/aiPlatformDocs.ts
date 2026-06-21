/** AI 平台 Tab 说明文档块 */
export interface AiPlatformDocBlock {
  /** 模块标题 */
  title: string
  /** 原理说明 */
  principle: string
  /** 使用说明（逐条） */
  usage: string[]
}

/** Prompt 工程 Tab 文档 */
export const AI_PLATFORM_PROMPT_DOC: AiPlatformDocBlock = {
  title: 'Prompt 工程',
  principle:
    'Prompt 模板存储于 lineage.prompt_template，由 StateGraph 各节点（ai_analyze、lineage_chat 等）在运行时加载。修改后热更新缓存，无需重启服务；版本号用于评测对照与回滚识别。',
  usage: [
    '点击「模板列表」选择要编辑的 Prompt 类型（如 AI 血缘分析、智能对话）。',
    '在「编辑」Tab 修改正文与版本号，保存后立即生效；非管理员仅可只读查看。',
    '「评测」Tab 可对当前模板跑样例集，对比输出质量（需管理员权限）。',
    '对话类 Prompt 建议在正文中说明工具调用规范与回答风格，避免与 RAG 片段重复堆砌。'
  ]
}

/** MCP 工具 Tab 文档 */
export const AI_PLATFORM_MCP_DOC: AiPlatformDocBlock = {
  title: 'MCP 工具',
  principle:
    'MCP（Model Context Protocol）将血缘查询、影响分析等能力封装为 Agent 可调 Tool。平台内置 MCP Server 注册工具清单；此处开关控制各 Tool 是否暴露给 AI 工作区与 Chat 链路，并展示今日调用统计。',
  usage: [
    '通过表格「启用」列开关单个 Tool；关闭后 Agent 无法调用该工具，但历史会话不受影响。',
    '修改配置后若 Tool 列表未刷新，可点击「重启 MCP Server」。',
    '接入外部 MCP Server 或自定义 Tool 请参阅下方「MCP Server 接入文档」。',
    'Tool 调用日志可在 AI 工作区右栏「工具」面板查看（若已启用对应 US）。'
  ]
}

/** 质量观测 Tab 文档 */
export const AI_PLATFORM_QUALITY_DOC: AiPlatformDocBlock = {
  title: '质量观测',
  principle:
    '指标来自分析任务与 AI 调用链路的聚合统计：CONFLICT 率反映解析器与 AI 结果分歧；HYBRID 率、失败率、P95 延迟用于容量与稳定性评估；人工采纳率关联冲突审核闭环。',
  usage: [
    '进入本 Tab 自动拉取最新指标；点击「刷新指标」获取实时数据。',
    'CONFLICT 率升高时，优先在 Prompt Tab 检查 ai_analyze 模板，并在血缘详情页处理待审冲突。',
    '「今日 AI 调用」与 P95 延迟可用于判断是否需扩容模型配额或切换更快模型。',
    '后续将与 Prompt 评测 Tab 联动，形成「改 Prompt → 跑评测 → 看板验证」闭环。'
  ]
}
