/** 设置中心 admin 子路由（静态注册，避免与动态 /system 重复） */
export const SETTINGS_ADMIN_ROUTES = [
  {
    path: 'admin/user',
    name: 'SettingsAdminUser',
    component: () => import('../views/system/user/index.vue'),
    meta: { title: '用户管理', hubGroup: 'admin' }
  },
  {
    path: 'admin/role',
    name: 'SettingsAdminRole',
    component: () => import('../views/system/role/index.vue'),
    meta: { title: '角色管理', hubGroup: 'admin' }
  },
  {
    path: 'admin/menu',
    name: 'SettingsAdminMenu',
    component: () => import('../views/system/menu/index.vue'),
    meta: { title: '菜单管理', hubGroup: 'admin' }
  },
  {
    path: 'admin/dept',
    name: 'SettingsAdminDept',
    component: () => import('../views/system/dept/index.vue'),
    meta: { title: '部门管理', hubGroup: 'admin' }
  },
  {
    path: 'admin/post',
    name: 'SettingsAdminPost',
    component: () => import('../views/system/post/index.vue'),
    meta: { title: '岗位管理', hubGroup: 'admin' }
  },
  {
    path: 'admin/dict',
    name: 'SettingsAdminDict',
    component: () => import('../views/system/dict/index.vue'),
    meta: { title: '字典管理', hubGroup: 'admin' }
  },
  {
    path: 'admin/config',
    name: 'SettingsAdminConfig',
    component: () => import('../views/system/config/index.vue'),
    meta: { title: '系统参数', hubGroup: 'admin' }
  },
  {
    path: 'admin/table-ui',
    name: 'SettingsAdminTableUi',
    component: () => import('../views/settings/admin/TableBehaviorSettings.vue'),
    meta: { title: '表格行为', hubGroup: 'admin' }
  },
  {
    path: 'admin/ai-model',
    name: 'SettingsAdminAiModel',
    component: () => import('../views/system/ai-model/index.vue'),
    meta: { title: '模型资源', hubGroup: 'admin' }
  },
  {
    path: 'admin/prompts',
    name: 'SettingsAdminPrompts',
    component: () => import('../views/settings/PromptStudio.vue'),
    meta: { title: 'Prompt 工程台', hubGroup: 'admin' }
  },
  {
    path: 'admin/knowledge',
    name: 'SettingsAdminKnowledge',
    component: () => import('../views/settings/admin/KnowledgeGovernance.vue'),
    meta: { title: 'RAG 知识治理', hubGroup: 'admin' }
  }
]

/** 旧 /system/* 兼容重定向 */
export const LEGACY_SYSTEM_REDIRECTS = [
  { path: '/system/user', redirect: '/settings/admin/user' },
  { path: '/system/role', redirect: '/settings/admin/role' },
  { path: '/system/menu', redirect: '/settings/admin/menu' },
  { path: '/system/dept', redirect: '/settings/admin/dept' },
  { path: '/system/post', redirect: '/settings/admin/post' },
  { path: '/system/dict', redirect: '/settings/admin/dict' },
  { path: '/system/config', redirect: '/settings/admin/config' },
  { path: '/system/ai-model', redirect: '/settings/admin/ai-model' },
  {
    path: '/system',
    redirect: '/settings/admin/user'
  }
]
