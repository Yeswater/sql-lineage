-- ============================================================
-- 阶段 8+：IAM + AI 模型管理表结构、菜单种子与增量迁移
-- 执行：psql -U lineage -d sql_lineage -f docs/sql/iam-migration.sql
-- Docker 初始化：postgres 容器按序执行 01-schema.sql + 02-iam.sql
-- ============================================================

BEGIN;

SET search_path TO lineage, public;

-- ------------------------------------------------------------
-- 部门表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.sys_dept (
    id              BIGSERIAL       PRIMARY KEY,
    parent_id       BIGINT          NOT NULL DEFAULT 0,
    ancestors       VARCHAR(512)    NOT NULL DEFAULT '',
    dept_name       VARCHAR(64)     NOT NULL,
    order_num       INTEGER         NOT NULL DEFAULT 0,
    leader          VARCHAR(64),
    phone           VARCHAR(32),
    email           VARCHAR(128),
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.sys_dept IS '部门表：组织架构树';
COMMENT ON COLUMN lineage.sys_dept.id IS '部门 ID';
COMMENT ON COLUMN lineage.sys_dept.parent_id IS '父部门 ID，根为 0';
COMMENT ON COLUMN lineage.sys_dept.ancestors IS '祖级列表，逗号分隔';
COMMENT ON COLUMN lineage.sys_dept.dept_name IS '部门名称';
COMMENT ON COLUMN lineage.sys_dept.order_num IS '显示顺序';
COMMENT ON COLUMN lineage.sys_dept.leader IS '负责人';
COMMENT ON COLUMN lineage.sys_dept.phone IS '联系电话';
COMMENT ON COLUMN lineage.sys_dept.email IS '邮箱';
COMMENT ON COLUMN lineage.sys_dept.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_dept.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_dept.updated_at IS '最后更新时间';

-- ------------------------------------------------------------
-- 岗位表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.sys_post (
    id              BIGSERIAL       PRIMARY KEY,
    post_code       VARCHAR(64)     NOT NULL,
    post_name       VARCHAR(64)     NOT NULL,
    order_num       INTEGER         NOT NULL DEFAULT 0,
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    remark          VARCHAR(256),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_post_code UNIQUE (post_code)
);

COMMENT ON TABLE lineage.sys_post IS '岗位表';
COMMENT ON COLUMN lineage.sys_post.id IS '岗位 ID';
COMMENT ON COLUMN lineage.sys_post.post_code IS '岗位编码';
COMMENT ON COLUMN lineage.sys_post.post_name IS '岗位名称';
COMMENT ON COLUMN lineage.sys_post.order_num IS '显示顺序';
COMMENT ON COLUMN lineage.sys_post.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_post.remark IS '备注';
COMMENT ON COLUMN lineage.sys_post.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_post.updated_at IS '最后更新时间';

-- ------------------------------------------------------------
-- 用户表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.sys_user (
    id              BIGSERIAL       PRIMARY KEY,
    dept_id         BIGINT,
    username        VARCHAR(64)     NOT NULL,
    nick_name       VARCHAR(64)     NOT NULL DEFAULT '',
    password        VARCHAR(128)    NOT NULL,
    email           VARCHAR(128),
    phone           VARCHAR(32),
    avatar          VARCHAR(256),
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    login_ip        VARCHAR(64),
    login_date      TIMESTAMP,
    remark          VARCHAR(256),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_user_username UNIQUE (username)
);

COMMENT ON TABLE lineage.sys_user IS '系统用户表';
COMMENT ON COLUMN lineage.sys_user.id IS '用户 ID';
COMMENT ON COLUMN lineage.sys_user.dept_id IS '所属部门 ID';
COMMENT ON COLUMN lineage.sys_user.username IS '登录账号';
COMMENT ON COLUMN lineage.sys_user.nick_name IS '用户昵称';
COMMENT ON COLUMN lineage.sys_user.password IS 'BCrypt 加密密码';
COMMENT ON COLUMN lineage.sys_user.email IS '邮箱';
COMMENT ON COLUMN lineage.sys_user.phone IS '手机号';
COMMENT ON COLUMN lineage.sys_user.avatar IS '头像地址';
COMMENT ON COLUMN lineage.sys_user.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_user.login_ip IS '最后登录 IP';
COMMENT ON COLUMN lineage.sys_user.login_date IS '最后登录时间';
COMMENT ON COLUMN lineage.sys_user.remark IS '备注';
COMMENT ON COLUMN lineage.sys_user.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_user.updated_at IS '最后更新时间';

-- ------------------------------------------------------------
-- 角色表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.sys_role (
    id                      BIGSERIAL       PRIMARY KEY,
    role_name               VARCHAR(64)     NOT NULL,
    role_key                VARCHAR(64)     NOT NULL,
    order_num               INTEGER         NOT NULL DEFAULT 0,
    data_scope              VARCHAR(16)     NOT NULL DEFAULT 'ALL',
    menu_check_strictly     BOOLEAN         NOT NULL DEFAULT TRUE,
    status                  VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    remark                  VARCHAR(256),
    created_at              TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_role_key UNIQUE (role_key)
);

COMMENT ON TABLE lineage.sys_role IS '角色表';
COMMENT ON COLUMN lineage.sys_role.id IS '角色 ID';
COMMENT ON COLUMN lineage.sys_role.role_name IS '角色名称';
COMMENT ON COLUMN lineage.sys_role.role_key IS '角色权限字符';
COMMENT ON COLUMN lineage.sys_role.order_num IS '显示顺序';
COMMENT ON COLUMN lineage.sys_role.data_scope IS '数据范围：ALL/CUSTOM/DEPT/DEPT_AND_CHILD/SELF';
COMMENT ON COLUMN lineage.sys_role.menu_check_strictly IS '菜单树父子是否关联';
COMMENT ON COLUMN lineage.sys_role.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_role.remark IS '备注';
COMMENT ON COLUMN lineage.sys_role.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_role.updated_at IS '最后更新时间';

-- ------------------------------------------------------------
-- 菜单权限表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.sys_menu (
    id              BIGSERIAL       PRIMARY KEY,
    parent_id       BIGINT          NOT NULL DEFAULT 0,
    menu_name       VARCHAR(64)     NOT NULL,
    order_num       INTEGER         NOT NULL DEFAULT 0,
    path            VARCHAR(256),
    component       VARCHAR(256),
    query_param     VARCHAR(256),
    menu_type       VARCHAR(1)      NOT NULL DEFAULT 'C',
    visible         BOOLEAN         NOT NULL DEFAULT TRUE,
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    perms           VARCHAR(128),
    icon            VARCHAR(64),
    is_frame        BOOLEAN         NOT NULL DEFAULT FALSE,
    is_cache        BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.sys_menu IS '菜单与按钮权限表';
COMMENT ON COLUMN lineage.sys_menu.id IS '菜单 ID';
COMMENT ON COLUMN lineage.sys_menu.parent_id IS '父菜单 ID';
COMMENT ON COLUMN lineage.sys_menu.menu_name IS '菜单名称';
COMMENT ON COLUMN lineage.sys_menu.order_num IS '显示顺序';
COMMENT ON COLUMN lineage.sys_menu.path IS '路由地址';
COMMENT ON COLUMN lineage.sys_menu.component IS '组件路径';
COMMENT ON COLUMN lineage.sys_menu.query_param IS '路由参数';
COMMENT ON COLUMN lineage.sys_menu.menu_type IS '类型：M 目录 / C 菜单 / F 按钮';
COMMENT ON COLUMN lineage.sys_menu.visible IS '是否显示';
COMMENT ON COLUMN lineage.sys_menu.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_menu.perms IS '权限标识';
COMMENT ON COLUMN lineage.sys_menu.icon IS '菜单图标';
COMMENT ON COLUMN lineage.sys_menu.is_frame IS '是否外链';
COMMENT ON COLUMN lineage.sys_menu.is_cache IS '是否缓存';
COMMENT ON COLUMN lineage.sys_menu.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_menu.updated_at IS '最后更新时间';

-- 关联表
CREATE TABLE IF NOT EXISTS lineage.sys_user_role (
    user_id         BIGINT          NOT NULL,
    role_id         BIGINT          NOT NULL,
    PRIMARY KEY (user_id, role_id)
);
COMMENT ON TABLE lineage.sys_user_role IS '用户与角色关联表';
COMMENT ON COLUMN lineage.sys_user_role.user_id IS '用户 ID';
COMMENT ON COLUMN lineage.sys_user_role.role_id IS '角色 ID';

CREATE TABLE IF NOT EXISTS lineage.sys_user_post (
    user_id         BIGINT          NOT NULL,
    post_id         BIGINT          NOT NULL,
    PRIMARY KEY (user_id, post_id)
);
COMMENT ON TABLE lineage.sys_user_post IS '用户与岗位关联表';
COMMENT ON COLUMN lineage.sys_user_post.user_id IS '用户 ID';
COMMENT ON COLUMN lineage.sys_user_post.post_id IS '岗位 ID';

CREATE TABLE IF NOT EXISTS lineage.sys_role_menu (
    role_id         BIGINT          NOT NULL,
    menu_id         BIGINT          NOT NULL,
    PRIMARY KEY (role_id, menu_id)
);
COMMENT ON TABLE lineage.sys_role_menu IS '角色与菜单关联表';
COMMENT ON COLUMN lineage.sys_role_menu.role_id IS '角色 ID';
COMMENT ON COLUMN lineage.sys_role_menu.menu_id IS '菜单 ID';

CREATE TABLE IF NOT EXISTS lineage.sys_role_dept (
    role_id         BIGINT          NOT NULL,
    dept_id         BIGINT          NOT NULL,
    PRIMARY KEY (role_id, dept_id)
);
COMMENT ON TABLE lineage.sys_role_dept IS '角色与部门关联表（自定义数据权限）';
COMMENT ON COLUMN lineage.sys_role_dept.role_id IS '角色 ID';
COMMENT ON COLUMN lineage.sys_role_dept.dept_id IS '部门 ID';

-- 字典
CREATE TABLE IF NOT EXISTS lineage.sys_dict_type (
    id              BIGSERIAL       PRIMARY KEY,
    dict_name       VARCHAR(64)     NOT NULL,
    dict_type       VARCHAR(64)     NOT NULL,
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    remark          VARCHAR(256),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_dict_type UNIQUE (dict_type)
);
COMMENT ON TABLE lineage.sys_dict_type IS '字典类型表';
COMMENT ON COLUMN lineage.sys_dict_type.id IS '字典类型 ID';
COMMENT ON COLUMN lineage.sys_dict_type.dict_name IS '字典名称';
COMMENT ON COLUMN lineage.sys_dict_type.dict_type IS '字典类型标识';
COMMENT ON COLUMN lineage.sys_dict_type.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_dict_type.remark IS '备注';
COMMENT ON COLUMN lineage.sys_dict_type.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_dict_type.updated_at IS '最后更新时间';

CREATE TABLE IF NOT EXISTS lineage.sys_dict_data (
    id              BIGSERIAL       PRIMARY KEY,
    dict_type       VARCHAR(64)     NOT NULL,
    dict_label      VARCHAR(64)     NOT NULL,
    dict_value      VARCHAR(64)     NOT NULL,
    order_num       INTEGER         NOT NULL DEFAULT 0,
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    remark          VARCHAR(256),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE lineage.sys_dict_data IS '字典数据表';
COMMENT ON COLUMN lineage.sys_dict_data.id IS '字典数据 ID';
COMMENT ON COLUMN lineage.sys_dict_data.dict_type IS '字典类型标识';
COMMENT ON COLUMN lineage.sys_dict_data.dict_label IS '字典标签';
COMMENT ON COLUMN lineage.sys_dict_data.dict_value IS '字典键值';
COMMENT ON COLUMN lineage.sys_dict_data.order_num IS '显示顺序';
COMMENT ON COLUMN lineage.sys_dict_data.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_dict_data.remark IS '备注';
COMMENT ON COLUMN lineage.sys_dict_data.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_dict_data.updated_at IS '最后更新时间';

-- AI 模型
CREATE TABLE IF NOT EXISTS lineage.ai_model (
    id              BIGSERIAL       PRIMARY KEY,
    model_name      VARCHAR(128)    NOT NULL,
    provider        VARCHAR(32)     NOT NULL,
    base_url        VARCHAR(256)    NOT NULL,
    api_key_enc     VARCHAR(512)    NOT NULL DEFAULT '',
    model_code      VARCHAR(128)    NOT NULL,
    temperature     NUMERIC(4,2)    NOT NULL DEFAULT 0.10,
    max_tokens      INTEGER         NOT NULL DEFAULT 4096,
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    remark          VARCHAR(256),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE lineage.ai_model IS 'AI 大模型配置表';
COMMENT ON COLUMN lineage.ai_model.id IS '模型 ID';
COMMENT ON COLUMN lineage.ai_model.model_name IS '展示名称';
COMMENT ON COLUMN lineage.ai_model.provider IS '提供商：OPENAI_COMPAT 等';
COMMENT ON COLUMN lineage.ai_model.base_url IS 'API 基础地址';
COMMENT ON COLUMN lineage.ai_model.api_key_enc IS '加密后的 API Key';
COMMENT ON COLUMN lineage.ai_model.model_code IS '模型编码（如 deepseek-v4-flash）';
COMMENT ON COLUMN lineage.ai_model.temperature IS '温度参数';
COMMENT ON COLUMN lineage.ai_model.max_tokens IS '最大 Token';
COMMENT ON COLUMN lineage.ai_model.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.ai_model.remark IS '备注';
COMMENT ON COLUMN lineage.ai_model.created_at IS '创建时间';
COMMENT ON COLUMN lineage.ai_model.updated_at IS '最后更新时间';

CREATE TABLE IF NOT EXISTS lineage.ai_model_scenario (
    id              BIGSERIAL       PRIMARY KEY,
    scenario        VARCHAR(32)     NOT NULL,
    model_id        BIGINT          NOT NULL REFERENCES lineage.ai_model(id),
    priority        INTEGER         NOT NULL DEFAULT 0,
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ai_model_scenario UNIQUE (scenario, model_id)
);
COMMENT ON TABLE lineage.ai_model_scenario IS 'AI 模型场景绑定表';
COMMENT ON COLUMN lineage.ai_model_scenario.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_model_scenario.scenario IS '场景：ANALYZE/CHAT/SCHEMA_SUGGEST/AUTO_FIX';
COMMENT ON COLUMN lineage.ai_model_scenario.model_id IS '模型 ID';
COMMENT ON COLUMN lineage.ai_model_scenario.priority IS '优先级，越小越优先';
COMMENT ON COLUMN lineage.ai_model_scenario.created_at IS '创建时间';

CREATE TABLE IF NOT EXISTS lineage.ai_chat_session (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         BIGINT          NOT NULL,
    title           VARCHAR(128)    NOT NULL DEFAULT '新对话',
    analysis_id     BIGINT,
    model_id        BIGINT,
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE lineage.ai_chat_session IS 'AI 对话会话表';
COMMENT ON COLUMN lineage.ai_chat_session.id IS '会话 ID';
COMMENT ON COLUMN lineage.ai_chat_session.user_id IS '用户 ID';
COMMENT ON COLUMN lineage.ai_chat_session.title IS '会话标题';
COMMENT ON COLUMN lineage.ai_chat_session.analysis_id IS '关联分析 ID';
COMMENT ON COLUMN lineage.ai_chat_session.model_id IS '使用的模型 ID';
COMMENT ON COLUMN lineage.ai_chat_session.created_at IS '创建时间';
COMMENT ON COLUMN lineage.ai_chat_session.updated_at IS '最后更新时间';

CREATE TABLE IF NOT EXISTS lineage.ai_chat_message (
    id              BIGSERIAL       PRIMARY KEY,
    session_id      BIGINT          NOT NULL REFERENCES lineage.ai_chat_session(id) ON DELETE CASCADE,
    role            VARCHAR(16)     NOT NULL,
    content         TEXT            NOT NULL,
    tool_calls_json TEXT,
    task_id         VARCHAR(64),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE lineage.ai_chat_message IS 'AI 对话消息表';
COMMENT ON COLUMN lineage.ai_chat_message.id IS '消息 ID';
COMMENT ON COLUMN lineage.ai_chat_message.session_id IS '会话 ID';
COMMENT ON COLUMN lineage.ai_chat_message.role IS '角色：user / assistant';
COMMENT ON COLUMN lineage.ai_chat_message.content IS '消息内容';
COMMENT ON COLUMN lineage.ai_chat_message.tool_calls_json IS 'Tool 调用 JSON（ChatToolCallVO 数组）';
COMMENT ON COLUMN lineage.ai_chat_message.task_id IS '关联异步分析任务 ID';
COMMENT ON COLUMN lineage.ai_chat_message.created_at IS '创建时间';

CREATE TABLE IF NOT EXISTS lineage.sys_api_key (
    id              BIGSERIAL       PRIMARY KEY,
    key_name        VARCHAR(64)     NOT NULL,
    api_key_hash    VARCHAR(128)    NOT NULL,
    status          VARCHAR(8)      NOT NULL DEFAULT 'ACTIVE',
    remark          VARCHAR(256),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_api_key_hash UNIQUE (api_key_hash)
);
COMMENT ON TABLE lineage.sys_api_key IS 'SDK 集成 API Key 表';
COMMENT ON COLUMN lineage.sys_api_key.id IS '主键 ID';
COMMENT ON COLUMN lineage.sys_api_key.key_name IS '密钥名称';
COMMENT ON COLUMN lineage.sys_api_key.api_key_hash IS 'API Key SHA-256 哈希';
COMMENT ON COLUMN lineage.sys_api_key.status IS '状态：ACTIVE / DISABLED';
COMMENT ON COLUMN lineage.sys_api_key.remark IS '备注';
COMMENT ON COLUMN lineage.sys_api_key.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sys_api_key.updated_at IS '最后更新时间';

-- 业务表扩展：数据权限字段
ALTER TABLE lineage.datasource ADD COLUMN IF NOT EXISTS create_by BIGINT;
ALTER TABLE lineage.datasource ADD COLUMN IF NOT EXISTS dept_id BIGINT;
COMMENT ON COLUMN lineage.datasource.create_by IS '创建人用户 ID';
COMMENT ON COLUMN lineage.datasource.dept_id IS '所属部门 ID';

ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS create_by BIGINT;
ALTER TABLE lineage.lineage_analysis ADD COLUMN IF NOT EXISTS dept_id BIGINT;
COMMENT ON COLUMN lineage.lineage_analysis.create_by IS '创建人用户 ID';
COMMENT ON COLUMN lineage.lineage_analysis.dept_id IS '所属部门 ID';

ALTER TABLE lineage.analysis_task ADD COLUMN IF NOT EXISTS create_by BIGINT;
ALTER TABLE lineage.analysis_task ADD COLUMN IF NOT EXISTS dept_id BIGINT;
COMMENT ON COLUMN lineage.analysis_task.create_by IS '创建人用户 ID';
COMMENT ON COLUMN lineage.analysis_task.dept_id IS '所属部门 ID';

-- 种子：部门、岗位、管理员（密码 admin123）
INSERT INTO lineage.sys_dept (id, parent_id, ancestors, dept_name, order_num, status)
SELECT 1, 0, '0', 'SQL血缘平台', 0, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_dept WHERE id = 1);

INSERT INTO lineage.sys_post (id, post_code, post_name, order_num, status)
SELECT 1, 'ceo', '董事长', 1, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_post WHERE id = 1);

INSERT INTO lineage.sys_user (id, dept_id, username, nick_name, password, status)
SELECT 1, 1, 'admin', '超级管理员', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_user WHERE id = 1);

INSERT INTO lineage.sys_role (id, role_name, role_key, order_num, data_scope, status)
SELECT 1, '超级管理员', 'admin', 1, 'ALL', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_role WHERE id = 1);

INSERT INTO lineage.sys_user_role (user_id, role_id)
SELECT 1, 1 WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_user_role WHERE user_id = 1 AND role_id = 1);

-- 菜单种子（仅当 sys_menu 为空时）
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM lineage.sys_menu LIMIT 1) THEN
        -- 菜单种子（2026-06 当前栏目：血缘工作台 / 运维中心 / AI 平台 / 个人偏好 / 系统管理）
        INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, status, perms, icon) VALUES
        (1, 0, '血缘工作台', 1, '', NULL, 'M', TRUE, 'ACTIVE', NULL, 'DataAnalysis'),
        (2, 1, 'AI 工作区', 1, 'dashboard', 'dashboard/index', 'C', TRUE, 'ACTIVE', NULL, 'DataAnalysis'),
        (3, 1, '血缘分析', 2, 'lineage', 'lineage/index', 'C', TRUE, 'ACTIVE', NULL, 'List'),
        (4, 1, '血缘图谱', 3, 'data-browser', 'data-browser/index', 'C', TRUE, 'ACTIVE', NULL, 'Share'),
        (5, 1, '流程跟踪', 4, 'flow-tracking', 'flow-tracking/index', 'C', TRUE, 'ACTIVE', NULL, 'Operation'),
        (11, 1, '实时血缘', 5, 'realtime', 'realtime/index', 'C', TRUE, 'ACTIVE', NULL, 'Monitor'),
        (20, 0, '运维中心', 2, '', NULL, 'M', TRUE, 'ACTIVE', NULL, 'Tools'),
        (21, 20, '错误日志', 1, 'ops/error-logs', 'ops/error-logs/index', 'C', TRUE, 'ACTIVE', NULL, 'Warning'),
        (212, 20, '监控大盘', 2, 'ops/monitoring', 'ops/monitoring/index', 'C', TRUE, 'ACTIVE', NULL, 'Monitor'),
        (242, 0, 'AI 平台', 3, '', NULL, 'M', TRUE, 'ACTIVE', NULL, 'MagicStick'),
        (2421, 242, 'AI 平台', 1, 'ai-platform', 'settings/AiPlatformHub', 'C', TRUE, 'ACTIVE', NULL, 'MagicStick'),
        (2215, 2421, 'MCP 接入文档', 1, 'mcp-doc', 'McpDocView', 'C', FALSE, 'ACTIVE', NULL, 'Document'),
        (221, 0, '个人偏好', 4, '', NULL, 'M', TRUE, 'ACTIVE', NULL, 'User'),
        (2211, 221, '外观设置', 1, 'appearance', 'settings/SettingsAppearance', 'C', TRUE, 'ACTIVE', NULL, 'Brush'),
        (2212, 221, '解析引擎', 2, 'parser', 'settings/SettingsParser', 'C', TRUE, 'ACTIVE', NULL, 'Cpu'),
        (2216, 2211, '置信度说明', 2, 'confidence-doc', 'ConfidenceDocView', 'C', FALSE, 'ACTIVE', NULL, 'QuestionFilled'),
        (30, 0, '系统管理', 5, '', NULL, 'M', TRUE, 'ACTIVE', NULL, 'Tools'),
        (31, 30, '用户管理', 1, 'admin/user', 'system/user/index', 'C', TRUE, 'ACTIVE', 'system:user:list', 'User'),
        (243, 30, '权限管理', 2, 'admin/permission', 'settings/PermissionHub', 'C', TRUE, 'ACTIVE', 'system:role:list', 'Lock'),
        (36, 30, '字典管理', 3, 'admin/dict', 'system/dict/index', 'C', TRUE, 'ACTIVE', 'system:dict:list', 'Collection'),
        (37, 30, '系统参数', 4, 'admin/config', 'system/config/index', 'C', TRUE, 'ACTIVE', 'system:config:list', 'Edit'),
        (39, 30, '表格行为', 5, 'admin/table-ui', 'settings/admin/TableBehaviorSettings', 'C', TRUE, 'ACTIVE', 'system:config:list', 'Grid'),
        (311, 31, '用户查询', 1, '', NULL, 'F', TRUE, 'ACTIVE', 'system:user:query', ''),
        (312, 31, '用户新增', 2, '', NULL, 'F', TRUE, 'ACTIVE', 'system:user:add', ''),
        (313, 31, '用户修改', 3, '', NULL, 'F', TRUE, 'ACTIVE', 'system:user:edit', ''),
        (314, 31, '用户删除', 4, '', NULL, 'F', TRUE, 'ACTIVE', 'system:user:remove', ''),
        (321, 243, '角色查询', 1, '', NULL, 'F', TRUE, 'ACTIVE', 'system:role:query', ''),
        (322, 243, '角色新增', 2, '', NULL, 'F', TRUE, 'ACTIVE', 'system:role:add', ''),
        (323, 243, '角色修改', 3, '', NULL, 'F', TRUE, 'ACTIVE', 'system:role:edit', ''),
        (324, 243, '角色删除', 4, '', NULL, 'F', TRUE, 'ACTIVE', 'system:role:remove', '');

        INSERT INTO lineage.sys_role_menu (role_id, menu_id)
        SELECT 1, id FROM lineage.sys_menu;
    END IF;
END $$;

-- 修正历史种子菜单绝对 path（避免前端 MainLayout 子路由空白）
UPDATE lineage.sys_menu SET path = 'dashboard' WHERE id = 2 AND path IN ('/', '/dashboard');
UPDATE lineage.sys_menu SET path = 'lineage' WHERE id = 3 AND path IN ('/lineage', 'lineage');
UPDATE lineage.sys_menu SET path = 'data-browser' WHERE id = 4 AND path IN ('/data-browser', 'data-browser');
UPDATE lineage.sys_menu SET path = 'flow-tracking' WHERE id = 5 AND path IN ('/flow-tracking', 'flow-tracking');
UPDATE lineage.sys_menu SET path = 'realtime' WHERE id = 11 AND path IN ('/realtime', 'realtime');
UPDATE lineage.sys_menu SET path = 'ops/error-logs' WHERE id = 21 AND path IN ('/ops', 'ops', 'ops/error-logs');
UPDATE lineage.sys_menu SET path = 'settings' WHERE id = 22 AND path IN ('/settings', 'settings');
UPDATE lineage.sys_menu SET path = 'system' WHERE id = 30 AND path IN ('/system', 'system');

-- 栏目划分与命名优化（us_8_14）：已有库增量修正
UPDATE lineage.sys_menu SET menu_name = '血缘工作台', order_num = 1 WHERE id = 1;
UPDATE lineage.sys_menu SET menu_name = '血缘图谱' WHERE id = 4;
UPDATE lineage.sys_menu SET parent_id = 1, order_num = 5 WHERE id = 11;
UPDATE lineage.sys_menu SET menu_name = '运维中心', order_num = 2 WHERE id = 20;
UPDATE lineage.sys_menu SET menu_name = '设置中心', parent_id = 0, order_num = 3 WHERE id = 22;
UPDATE lineage.sys_menu SET order_num = 4 WHERE id = 30;
UPDATE lineage.sys_menu SET menu_name = '系统参数' WHERE id = 37;
UPDATE lineage.sys_menu SET menu_name = '模型资源' WHERE id = 38;
DELETE FROM lineage.sys_role_menu WHERE menu_id = 10;
DELETE FROM lineage.sys_menu WHERE id = 10;

-- 阶段 9（us_9_01）：工作台改名为 AI 工作区
UPDATE lineage.sys_menu SET menu_name = 'AI 工作区' WHERE id = 2;

-- 阶段 9（us_9_09）：Prompt 模板表
CREATE TABLE IF NOT EXISTS lineage.prompt_template (
    id              BIGSERIAL PRIMARY KEY,
    prompt_key      VARCHAR(64)     NOT NULL,
    content         TEXT            NOT NULL,
    version         VARCHAR(32)     NOT NULL DEFAULT 'v1',
    status          VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE',
    updated_by      VARCHAR(64),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_prompt_template_key UNIQUE (prompt_key)
);

COMMENT ON TABLE lineage.prompt_template IS 'AI Prompt 模板：运行时 CRUD 与版本管理';
COMMENT ON COLUMN lineage.prompt_template.id IS '主键 ID';
COMMENT ON COLUMN lineage.prompt_template.prompt_key IS 'Prompt 配置键，对应 PromptKey.configKey';
COMMENT ON COLUMN lineage.prompt_template.content IS 'Prompt 正文';
COMMENT ON COLUMN lineage.prompt_template.version IS '版本号';
COMMENT ON COLUMN lineage.prompt_template.status IS '状态：ACTIVE / INACTIVE';
COMMENT ON COLUMN lineage.prompt_template.updated_by IS '最后更新人用户名';
COMMENT ON COLUMN lineage.prompt_template.created_at IS '创建时间';
COMMENT ON COLUMN lineage.prompt_template.updated_at IS '最后更新时间';

-- US905 修复：持久化 Tool 调用与任务 ID，返回会话时恢复卡片
ALTER TABLE lineage.ai_chat_message ADD COLUMN IF NOT EXISTS tool_calls_json TEXT;
ALTER TABLE lineage.ai_chat_message ADD COLUMN IF NOT EXISTS task_id VARCHAR(64);
COMMENT ON COLUMN lineage.ai_chat_message.tool_calls_json IS 'Tool 调用 JSON（ChatToolCallVO 数组）';
COMMENT ON COLUMN lineage.ai_chat_message.task_id IS '关联异步分析任务 ID';

-- US912 Prompt 评测
CREATE TABLE IF NOT EXISTS lineage.prompt_eval_case (
    id              BIGSERIAL       PRIMARY KEY,
    prompt_key      VARCHAR(128)    NOT NULL,
    case_name       VARCHAR(128)    NOT NULL,
    input_text      TEXT            NOT NULL,
    expect_keywords VARCHAR(512),
    builtin         BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE lineage.prompt_eval_case IS 'Prompt 评测用例表';
COMMENT ON COLUMN lineage.prompt_eval_case.id IS '主键 ID';
COMMENT ON COLUMN lineage.prompt_eval_case.prompt_key IS '目标 Prompt 配置键';
COMMENT ON COLUMN lineage.prompt_eval_case.case_name IS '用例名称';
COMMENT ON COLUMN lineage.prompt_eval_case.input_text IS '输入文本';
COMMENT ON COLUMN lineage.prompt_eval_case.expect_keywords IS '期望关键词（逗号分隔）';
COMMENT ON COLUMN lineage.prompt_eval_case.builtin IS '是否内置用例';
COMMENT ON COLUMN lineage.prompt_eval_case.created_at IS '创建时间';
COMMENT ON COLUMN lineage.prompt_eval_case.updated_at IS '最后更新时间';

CREATE TABLE IF NOT EXISTS lineage.prompt_eval_run (
    id              BIGSERIAL       PRIMARY KEY,
    prompt_key      VARCHAR(128)    NOT NULL,
    passed_count    INT             NOT NULL DEFAULT 0,
    total_count     INT             NOT NULL DEFAULT 0,
    duration_ms     BIGINT,
    model_label     VARCHAR(64),
    result_json     TEXT,
    triggered_by    VARCHAR(64),
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE lineage.prompt_eval_run IS 'Prompt 评测运行记录表';
COMMENT ON COLUMN lineage.prompt_eval_run.id IS '主键 ID';
COMMENT ON COLUMN lineage.prompt_eval_run.prompt_key IS '目标 Prompt 配置键';
COMMENT ON COLUMN lineage.prompt_eval_run.passed_count IS '通过用例数';
COMMENT ON COLUMN lineage.prompt_eval_run.total_count IS '总用例数';
COMMENT ON COLUMN lineage.prompt_eval_run.duration_ms IS '总耗时毫秒';
COMMENT ON COLUMN lineage.prompt_eval_run.model_label IS '模型标识';
COMMENT ON COLUMN lineage.prompt_eval_run.result_json IS '详细结果 JSON';
COMMENT ON COLUMN lineage.prompt_eval_run.triggered_by IS '触发人';
COMMENT ON COLUMN lineage.prompt_eval_run.created_at IS '创建时间';

-- US922 知识片段治理
CREATE TABLE IF NOT EXISTS lineage.ai_knowledge_chunk (
    id              BIGSERIAL       PRIMARY KEY,
    title           VARCHAR(256)    NOT NULL,
    content         TEXT            NOT NULL,
    tags            VARCHAR(512),
    scope           VARCHAR(32)     NOT NULL DEFAULT 'LINEAGE',
    created_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE lineage.ai_knowledge_chunk IS 'AI 知识片段表';
COMMENT ON COLUMN lineage.ai_knowledge_chunk.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_knowledge_chunk.title IS '标题';
COMMENT ON COLUMN lineage.ai_knowledge_chunk.content IS '正文';
COMMENT ON COLUMN lineage.ai_knowledge_chunk.tags IS '标签（逗号分隔）';
COMMENT ON COLUMN lineage.ai_knowledge_chunk.scope IS '生效范围：CHAT / LINEAGE / AUDIT';
COMMENT ON COLUMN lineage.ai_knowledge_chunk.created_at IS '创建时间';
COMMENT ON COLUMN lineage.ai_knowledge_chunk.updated_at IS '最后更新时间';

-- 设置中心合并（us_8_15）：侧栏仅保留「设置中心」，系统管理子页迁入 Hub 内导航
UPDATE lineage.sys_menu SET menu_name = '设置中心' WHERE id = 22;
UPDATE lineage.sys_menu SET visible = FALSE WHERE id = 30;
UPDATE lineage.sys_menu SET visible = FALSE WHERE id IN (31, 32, 33, 34, 35, 36, 37, 38);

-- 运维中心导航拆分：分组改名，错误日志 / 监控大盘独立菜单
UPDATE lineage.sys_menu SET menu_name = '运维中心', order_num = 2 WHERE id = 20;
UPDATE lineage.sys_menu
SET menu_name = '错误日志',
    path = 'ops/error-logs',
    component = 'ops/error-logs/index',
    order_num = 1,
    icon = 'Warning'
WHERE id = 21;

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 212, 20, '监控大盘', 2, 'ops/monitoring', 'ops/monitoring/index', 'C', TRUE, NULL, 'Monitor'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 212);

INSERT INTO lineage.sys_role_menu (role_id, menu_id)
SELECT r.role_id, 212
FROM lineage.sys_role_menu r
WHERE r.menu_id = 21
  AND NOT EXISTS (SELECT 1 FROM lineage.sys_role_menu WHERE role_id = r.role_id AND menu_id = 212);

-- 009-005：设置中心个人偏好与系统管理纳入 sys_menu（侧栏与菜单管理统一数据源）
UPDATE lineage.sys_menu
SET menu_type = 'M',
    component = NULL,
    menu_name = '设置中心',
    path = 'settings',
    visible = TRUE,
    order_num = 3
WHERE id = 22;

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 221, 22, '个人偏好', 1, '', NULL, 'M', TRUE, NULL, 'User'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 221);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 2211, 221, '外观设置', 1, 'appearance', 'settings/SettingsAppearance', 'C', TRUE, NULL, 'Brush'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 2211);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 2212, 221, '解析引擎', 2, 'parser', 'settings/SettingsParser', 'C', TRUE, NULL, 'Cpu'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 2212);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 2213, 221, 'AI 分析配置', 3, 'ai', 'settings/SettingsAi', 'C', TRUE, NULL, 'MagicStick'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 2213);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 2214, 221, 'MCP 配置', 4, 'mcp', 'settings/SettingsMcp', 'C', TRUE, NULL, 'Connection'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 2214);

UPDATE lineage.sys_menu
SET parent_id = 22,
    order_num = 2,
    menu_name = '系统管理',
    path = '',
    menu_type = 'M',
    visible = TRUE
WHERE id = 30;

UPDATE lineage.sys_menu SET path = 'admin/user', visible = TRUE, order_num = 1 WHERE id = 31;
UPDATE lineage.sys_menu SET path = 'admin/role', visible = TRUE, order_num = 2 WHERE id = 32;
UPDATE lineage.sys_menu SET path = 'admin/menu', visible = TRUE, order_num = 3 WHERE id = 33;
UPDATE lineage.sys_menu SET path = 'admin/dept', visible = TRUE, order_num = 4 WHERE id = 34;
UPDATE lineage.sys_menu SET path = 'admin/post', visible = TRUE, order_num = 5 WHERE id = 35;
UPDATE lineage.sys_menu SET path = 'admin/dict', visible = TRUE, order_num = 6 WHERE id = 36;
UPDATE lineage.sys_menu SET path = 'admin/config', visible = TRUE, order_num = 7, menu_name = '系统参数' WHERE id = 37;
UPDATE lineage.sys_menu SET path = 'admin/ai-model', visible = TRUE, order_num = 8, menu_name = '模型资源' WHERE id = 38;

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 39, 30, '表格行为', 9, 'admin/table-ui', 'settings/admin/TableBehaviorSettings', 'C', TRUE, 'system:config:list', 'Grid'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 39);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 40, 30, 'Prompt 工程台', 10, 'admin/prompts', 'settings/PromptStudio', 'C', TRUE, 'system:config:list', 'EditPen'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 40);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon)
SELECT 41, 30, 'RAG 知识治理', 11, 'admin/knowledge', 'settings/admin/KnowledgeGovernance', 'C', TRUE, 'system:config:list', 'Collection'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 41);

INSERT INTO lineage.sys_role_menu (role_id, menu_id)
SELECT 1, mid
FROM unnest(ARRAY[221, 2211, 2212, 2213, 2214, 39, 40, 41]::BIGINT[]) AS mid
WHERE NOT EXISTS (
    SELECT 1 FROM lineage.sys_role_menu WHERE role_id = 1 AND menu_id = mid
);

-- US930：补全设置中心目录树（修复误删 id=22 或 parent_id 漂移）
INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, status, perms, icon)
SELECT 22, 0, '设置中心', 3, 'settings', NULL, 'M', TRUE, 'ACTIVE', NULL, 'Setting'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 22);

UPDATE lineage.sys_menu
SET parent_id = 22,
    order_num = 1,
    menu_name = '个人偏好',
    menu_type = 'M',
    path = '',
    component = NULL,
    visible = TRUE,
    status = 'ACTIVE',
    icon = COALESCE(NULLIF(TRIM(icon), ''), 'User')
WHERE id = 221;

UPDATE lineage.sys_menu
SET parent_id = 22,
    order_num = 2,
    menu_name = '系统管理',
    menu_type = 'M',
    path = '',
    component = NULL,
    visible = TRUE,
    status = 'ACTIVE',
    icon = COALESCE(NULLIF(TRIM(icon), ''), 'Tools')
WHERE id = 30;

UPDATE lineage.sys_menu SET order_num = 1 WHERE id = 1;
UPDATE lineage.sys_menu SET order_num = 2 WHERE id = 20;
UPDATE lineage.sys_menu SET order_num = 3 WHERE id = 22;

-- 设置中心 · 隐藏文档页（静态路由，菜单管理可维护，侧栏不展示）
INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, status, perms, icon)
SELECT 2215, 2214, 'MCP 接入文档', 1, 'mcp-doc', 'McpDocView', 'C', FALSE, 'ACTIVE', NULL, 'Document'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 2215);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, status, perms, icon)
SELECT 2216, 2211, '置信度说明', 2, 'confidence-doc', 'ConfidenceDocView', 'C', FALSE, 'ACTIVE', NULL, 'QuestionFilled'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 2216);

INSERT INTO lineage.sys_role_menu (role_id, menu_id)
SELECT 1, mid
FROM unnest(ARRAY[22, 2215, 2216]::BIGINT[]) AS mid
WHERE NOT EXISTS (
    SELECT 1 FROM lineage.sys_role_menu WHERE role_id = 1 AND menu_id = mid
);

-- US931：个人偏好/系统管理提升为一级目录，移除「设置中心」壳层
UPDATE lineage.sys_menu SET parent_id = 0, order_num = 3, menu_type = 'M', path = '', component = NULL, visible = TRUE, status = 'ACTIVE' WHERE id = 221;
UPDATE lineage.sys_menu SET parent_id = 0, order_num = 4, menu_type = 'M', path = '', component = NULL, visible = TRUE, status = 'ACTIVE' WHERE id = 30;
UPDATE lineage.sys_menu SET order_num = 1 WHERE id = 1;
UPDATE lineage.sys_menu SET order_num = 2 WHERE id = 20;
DELETE FROM lineage.sys_role_menu WHERE menu_id = 22;
DELETE FROM lineage.sys_menu WHERE id = 22;

-- US932：AI 平台一级分组，合并原 AI/MCP/模型/Prompt/RAG 五菜单
INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon, status)
SELECT 242, 0, 'AI 平台', 3, '', NULL, 'M', TRUE, NULL, 'MagicStick', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 242);

INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon, status)
SELECT 2421, 242, 'AI 平台', 1, 'ai-platform', 'settings/AiPlatformHub', 'C', TRUE, NULL, 'MagicStick', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 2421);

UPDATE lineage.sys_menu SET order_num = 4 WHERE id = 221;
UPDATE lineage.sys_menu SET order_num = 5 WHERE id = 30;

UPDATE lineage.sys_menu SET visible = FALSE, status = 'INACTIVE' WHERE id IN (2213, 2214, 38, 40, 41);

INSERT INTO lineage.sys_role_menu (role_id, menu_id)
SELECT 1, mid
FROM unnest(ARRAY[242, 2421]::BIGINT[]) AS mid
WHERE NOT EXISTS (
    SELECT 1 FROM lineage.sys_role_menu WHERE role_id = 1 AND menu_id = mid
);

-- US932 清理：物理删除已合并的分散菜单，MCP 文档挂到 AI 平台
DELETE FROM lineage.sys_role_menu WHERE menu_id IN (2213, 2214, 38, 40, 41);
DELETE FROM lineage.sys_menu WHERE id IN (2213, 2214, 38, 40, 41);
UPDATE lineage.sys_menu SET parent_id = 2421 WHERE id = 2215;

-- US933：权限管理 Hub，合并角色/部门/岗位/菜单四菜单
INSERT INTO lineage.sys_menu (id, parent_id, menu_name, order_num, path, component, menu_type, visible, perms, icon, status)
SELECT 243, 30, '权限管理', 2, 'admin/permission', 'settings/PermissionHub', 'C', TRUE, 'system:role:list', 'Lock', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_menu WHERE id = 243);

UPDATE lineage.sys_menu
SET path = 'admin/permission', component = 'settings/PermissionHub', visible = TRUE, menu_name = '权限管理', status = 'ACTIVE'
WHERE id = 243;

UPDATE lineage.sys_menu SET parent_id = 243 WHERE id IN (321, 322, 323, 324);

DELETE FROM lineage.sys_role_menu WHERE menu_id IN (32, 33, 34, 35);
DELETE FROM lineage.sys_menu WHERE id IN (32, 33, 34, 35);

INSERT INTO lineage.sys_role_menu (role_id, menu_id)
SELECT 1, 243
WHERE NOT EXISTS (
    SELECT 1 FROM lineage.sys_role_menu WHERE role_id = 1 AND menu_id = 243
);

-- 字典种子
INSERT INTO lineage.sys_dict_type (dict_name, dict_type, status)
SELECT '用户状态', 'sys_user_status', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_dict_type WHERE dict_type = 'sys_user_status');

INSERT INTO lineage.sys_dict_data (dict_type, dict_label, dict_value, order_num, status)
SELECT 'sys_user_status', '正常', 'ACTIVE', 1, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_dict_data WHERE dict_type = 'sys_user_status' AND dict_value = 'ACTIVE');

INSERT INTO lineage.sys_dict_data (dict_type, dict_label, dict_value, order_num, status)
SELECT 'sys_user_status', '停用', 'DISABLED', 2, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.sys_dict_data WHERE dict_type = 'sys_user_status' AND dict_value = 'DISABLED');

-- 种子显式 ID 后同步 BIGSERIAL 序列，避免新增 IAM 数据主键冲突
SELECT setval(pg_get_serial_sequence('lineage.sys_dept', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.sys_dept), 1));
SELECT setval(pg_get_serial_sequence('lineage.sys_post', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.sys_post), 1));
SELECT setval(pg_get_serial_sequence('lineage.sys_user', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.sys_user), 1));
SELECT setval(pg_get_serial_sequence('lineage.sys_role', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.sys_role), 1));
SELECT setval(pg_get_serial_sequence('lineage.sys_menu', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.sys_menu), 1));
SELECT setval(pg_get_serial_sequence('lineage.sys_dict_type', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.sys_dict_type), 1));
SELECT setval(pg_get_serial_sequence('lineage.sys_dict_data', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.sys_dict_data), 1));

COMMIT;
