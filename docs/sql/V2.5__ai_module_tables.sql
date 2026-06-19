-- ============================================================
-- V2.5 AI 智能化模块 — 新增表结构
-- ============================================================
-- 执行方式：psql -U lineage -d sql_lineage -f V2.5__ai_module_tables.sql

-- 1. AI 建议日志：记录 AI 对未知表的 schema 建议
CREATE TABLE IF NOT EXISTS lineage.ai_suggestion_log (
    id BIGSERIAL PRIMARY KEY,
    analysis_id BIGINT NOT NULL REFERENCES lineage.lineage_analysis(id),
    table_name VARCHAR(512) NOT NULL,
    suggested_schema_json TEXT,
    status VARCHAR(16) DEFAULT 'PENDING',
        -- PENDING / CONFIRMED / IGNORED
    gmt_create TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    gmt_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.ai_suggestion_log IS 'AI 智能建模建议日志';
COMMENT ON COLUMN lineage.ai_suggestion_log.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_suggestion_log.analysis_id IS '关联分析记录 ID';
COMMENT ON COLUMN lineage.ai_suggestion_log.table_name IS 'AI 发现的未知表名';
COMMENT ON COLUMN lineage.ai_suggestion_log.suggested_schema_json IS 'AI 建议的完整 schema（JSON 格式）';
COMMENT ON COLUMN lineage.ai_suggestion_log.status IS '建议状态：PENDING 待确认 / CONFIRMED 已确认 / IGNORED 已忽略';
COMMENT ON COLUMN lineage.ai_suggestion_log.gmt_create IS '创建时间';
COMMENT ON COLUMN lineage.ai_suggestion_log.gmt_modified IS '更新时间';

-- 2. AI 自动修复日志：记录 AI 对 CONFLICT 结果的修复建议
CREATE TABLE IF NOT EXISTS lineage.ai_auto_fix_log (
    id BIGSERIAL PRIMARY KEY,
    conflict_analysis_id BIGINT NOT NULL REFERENCES lineage.lineage_analysis(id),
    root_cause TEXT,
    proposed_fix_json TEXT,
    confidence DECIMAL(5,2),
    fix_action VARCHAR(16) DEFAULT 'PENDING',
        -- PENDING / APPLIED / REJECTED
    gmt_create TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    gmt_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.ai_auto_fix_log IS 'AI 自动修复建议日志';
COMMENT ON COLUMN lineage.ai_auto_fix_log.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_auto_fix_log.conflict_analysis_id IS 'CONFLICT 状态的分析记录 ID';
COMMENT ON COLUMN lineage.ai_auto_fix_log.root_cause IS 'AI 诊断的根因';
COMMENT ON COLUMN lineage.ai_auto_fix_log.proposed_fix_json IS '建议的修复内容（JSON）';
COMMENT ON COLUMN lineage.ai_auto_fix_log.confidence IS '置信度 0-100';
COMMENT ON COLUMN lineage.ai_auto_fix_log.fix_action IS '修复动作：PENDING 待处理 / APPLIED 已采纳 / REJECTED 已拒绝';
COMMENT ON COLUMN lineage.ai_auto_fix_log.gmt_create IS '创建时间';
COMMENT ON COLUMN lineage.ai_auto_fix_log.gmt_modified IS '更新时间';

-- 3. 实时 SQL 流日志
CREATE TABLE IF NOT EXISTS lineage.realtime_sql_log (
    id BIGSERIAL PRIMARY KEY,
    source VARCHAR(128) NOT NULL,
    sql_text TEXT NOT NULL,
    dialect VARCHAR(32) DEFAULT 'postgres',
    latency_ms INTEGER DEFAULT 0,
    capture_time TIMESTAMP NOT NULL,
    analysis_id BIGINT REFERENCES lineage.lineage_analysis(id),
    gmt_create TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.realtime_sql_log IS '实时血缘追踪 SQL 流日志';
COMMENT ON COLUMN lineage.realtime_sql_log.id IS '主键 ID';
COMMENT ON COLUMN lineage.realtime_sql_log.source IS '来源标识（如 production-pg）';
COMMENT ON COLUMN lineage.realtime_sql_log.sql_text IS '捕获的原始 SQL';
COMMENT ON COLUMN lineage.realtime_sql_log.dialect IS 'SQL 方言（如 postgres、mysql）';
COMMENT ON COLUMN lineage.realtime_sql_log.latency_ms IS '采集到处理的端到端延迟（毫秒）';
COMMENT ON COLUMN lineage.realtime_sql_log.capture_time IS 'SQL 被捕获的时间';
COMMENT ON COLUMN lineage.realtime_sql_log.analysis_id IS '关联的血缘分析记录 ID';
COMMENT ON COLUMN lineage.realtime_sql_log.gmt_create IS '创建时间';

-- 4. MCP Tool 配置
CREATE TABLE IF NOT EXISTS lineage.ai_mcp_config (
    id BIGSERIAL PRIMARY KEY,
    tool_name VARCHAR(128) NOT NULL UNIQUE,
    description TEXT,
    enabled BOOLEAN DEFAULT TRUE,
    today_call_count INTEGER DEFAULT 0,
    stats_date DATE DEFAULT CURRENT_DATE,
    gmt_create TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    gmt_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.ai_mcp_config IS 'MCP Server Tool 配置表';
COMMENT ON COLUMN lineage.ai_mcp_config.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_mcp_config.tool_name IS 'Tool 名称（如 analyze_lineage）';
COMMENT ON COLUMN lineage.ai_mcp_config.description IS 'Tool 描述';
COMMENT ON COLUMN lineage.ai_mcp_config.enabled IS '是否启用';
COMMENT ON COLUMN lineage.ai_mcp_config.today_call_count IS '今日调用次数';
COMMENT ON COLUMN lineage.ai_mcp_config.stats_date IS '统计日期';
COMMENT ON COLUMN lineage.ai_mcp_config.gmt_create IS '创建时间';
COMMENT ON COLUMN lineage.ai_mcp_config.gmt_modified IS '更新时间';

-- 5. MCP 调用统计历史
CREATE TABLE IF NOT EXISTS lineage.ai_mcp_stats (
    id BIGSERIAL PRIMARY KEY,
    tool_name VARCHAR(128) NOT NULL,
    call_count INTEGER DEFAULT 0,
    stats_date DATE NOT NULL,
    gmt_create TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(tool_name, stats_date)
);

COMMENT ON TABLE lineage.ai_mcp_stats IS 'MCP Tool 调用统计历史';
COMMENT ON COLUMN lineage.ai_mcp_stats.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_mcp_stats.tool_name IS 'Tool 名称（如 analyze_lineage）';
COMMENT ON COLUMN lineage.ai_mcp_stats.call_count IS '当日调用次数';
COMMENT ON COLUMN lineage.ai_mcp_stats.stats_date IS '统计日期';
COMMENT ON COLUMN lineage.ai_mcp_stats.gmt_create IS '创建时间';

-- 6. 插入默认 MCP Tool 配置
INSERT INTO lineage.ai_mcp_config (tool_name, description, enabled) VALUES
    ('analyze_lineage', 'SQL 血缘分析 Tool', TRUE),
    ('query_lineage', '查询血缘记录 Tool', TRUE),
    ('impact_analysis', '影响分析 Tool', FALSE),
    ('trace_analysis', '溯源分析 Tool', FALSE)
ON CONFLICT (tool_name) DO NOTHING;
