-- US611：系统配置表
CREATE TABLE IF NOT EXISTS lineage.system_config (
    id              BIGSERIAL     PRIMARY KEY,
    config_key      VARCHAR(128)  NOT NULL,
    config_value    TEXT          NOT NULL,
    value_type      VARCHAR(32)   NOT NULL DEFAULT 'STRING',
    label           VARCHAR(128)  NOT NULL,
    description     TEXT,
    category        VARCHAR(64)   NOT NULL DEFAULT 'general',
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_system_config_key UNIQUE (config_key)
);

COMMENT ON TABLE lineage.system_config IS '系统配置：分析模式、AI 开关等全局可持久化配置';
COMMENT ON COLUMN lineage.system_config.id IS '主键 ID';
COMMENT ON COLUMN lineage.system_config.config_key IS '配置键（唯一），如 analyze_mode';
COMMENT ON COLUMN lineage.system_config.config_value IS '配置值（字符串存储，按 value_type 解析）';
COMMENT ON COLUMN lineage.system_config.value_type IS '值类型：STRING / BOOLEAN / ENUM';
COMMENT ON COLUMN lineage.system_config.label IS '前端展示名称';
COMMENT ON COLUMN lineage.system_config.description IS '配置项详细说明（供设置页展开阅读）';
COMMENT ON COLUMN lineage.system_config.category IS '分类：parser / ai / appearance';
COMMENT ON COLUMN lineage.system_config.created_at IS '创建时间';
COMMENT ON COLUMN lineage.system_config.updated_at IS '最后更新时间';

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'analyze_mode', 'HYBRID', 'ENUM', '分析模式',
       '控制血缘分析主路径：HYBRID=解析器与 AI 融合；PARSER_ONLY=仅规则/Sidecar；AI_ONLY=仅大模型。影响导入、单条分析与批量任务默认行为。',
       'parser'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'analyze_mode');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'enable_ai_enhance', 'true', 'BOOLEAN', 'AI 增强',
       '是否在混合模式下启用 AI 节点。关闭后 StateGraph 在 parser_analyze 之后跳过 ai_analyze，仅保留解析器结果，适合离线或配额紧张环境。',
       'parser'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'enable_ai_enhance');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'parse_engine', 'auto', 'ENUM', '解析引擎',
       '首选 SQL 解析引擎：jSqlParser=内置；sqlGlot=Sidecar；auto=按方言自动选择（非 PG 优先 Sidecar）。仅影响解析器路径，不改变 AI 模型配置。',
       'parser'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'parse_engine');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'flow_tracking_auto_refresh', 'false', 'BOOLEAN', '流程跟踪自动刷新',
       '开启后流程跟踪页每 10 秒自动拉取任务列表；关闭时需手动刷新。默认关闭。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'flow_tracking_auto_refresh');
