/** 设置中心 · 个人偏好子导航 */
export const HUB_PERSONAL_NAV = [
  { path: '/settings/appearance', title: '外观设置' },
  { path: '/settings/parser', title: '解析引擎' },
  { path: '/settings/ai', title: 'AI 分析配置' },
  { path: '/settings/mcp', title: 'MCP 配置' }
] as const

/** 设置中心 · 系统管理子导航（perm 为空表示登录即可见） */
export const HUB_ADMIN_NAV = [
  { path: '/settings/admin/user', title: '用户管理', perm: 'system:user:list' },
  { path: '/settings/admin/role', title: '角色管理', perm: 'system:role:list' },
  { path: '/settings/admin/menu', title: '菜单管理', perm: 'system:menu:list' },
  { path: '/settings/admin/dept', title: '部门管理', perm: 'system:dept:list' },
  { path: '/settings/admin/post', title: '岗位管理', perm: 'system:post:list' },
  { path: '/settings/admin/dict', title: '字典管理', perm: 'system:dict:list' },
  { path: '/settings/admin/config', title: '系统参数', perm: 'system:config:list' },
  { path: '/settings/admin/table-ui', title: '表格行为', perm: 'system:config:list' },
  { path: '/settings/admin/ai-model', title: '模型资源', perm: 'system:aimodel:list' },
  { path: '/settings/admin/prompts', title: 'Prompt 工程台', perm: 'system:config:list' },
  { path: '/settings/admin/knowledge', title: 'RAG 知识治理', perm: 'system:config:list' }
] as const

/** 旧 /system/* 路径 → 设置中心 admin 子路径 */
export const LEGACY_SYSTEM_PATH_MAP: Record<string, string> = {
  user: '/settings/admin/user',
  role: '/settings/admin/role',
  menu: '/settings/admin/menu',
  dept: '/settings/admin/dept',
  post: '/settings/admin/post',
  dict: '/settings/admin/dict',
  config: '/settings/admin/config',
  'ai-model': '/settings/admin/ai-model',
  prompts: '/settings/admin/prompts',
  knowledge: '/settings/admin/knowledge'
}
