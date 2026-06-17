-- ============================================================
-- SQL 血缘分析 v2 数据库迁移脚本
-- 新增功能：SQL MD5 去重、错误日志、任务追踪、流程状态
-- ============================================================

-- 1. lineage_analysis 表新增字段：sql_md5（规范化后的 SQL MD5，用于去重）
ALTER TABLE lineage_analysis
    ADD COLUMN IF NOT EXISTS sql_md5          VARCHAR(64),                         -- 规范化 SQL 的 MD5 值（去重键）
    ADD COLUMN IF NOT EXISTS task_id          VARCHAR(64),                         -- 所属批处理任务 ID
    ADD COLUMN IF NOT EXISTS flow_state       VARCHAR(32)  DEFAULT 'COMPLETED';    -- 流程状态：PENDING / RUNNING / COMPLETED / FAILED
;

-- sql_md5 索引（加速去重查询）
CREATE INDEX IF NOT EXISTS idx_lineage_analysis_sql_md5 ON lineage_analysis(sql_md5);
-- task_id 索引（加速任务维度查询）
CREATE INDEX IF NOT EXISTS idx_lineage_analysis_task_id ON lineage_analysis(task_id);

-- 2. 批处理任务表：记录一次 Excel 导入或多 SQL 批次
CREATE TABLE IF NOT EXISTS analysis_task (
    id              BIGSERIAL       PRIMARY KEY,                                -- 主键 ID
    task_id         VARCHAR(64)     NOT NULL UNIQUE,                            -- 任务唯一标识（UUID）
    task_name       VARCHAR(255),                                               -- 任务名称（文件名等）
    total_count     INT             NOT NULL DEFAULT 0,                         -- 总 SQL 条数
    success_count   INT             NOT NULL DEFAULT 0,                         -- 成功条数
    failed_count    INT             NOT NULL DEFAULT 0,                         -- 失败条数
    skipped_count   INT             NOT NULL DEFAULT 0,                         -- 跳过条数（已去重）
    task_status     VARCHAR(32)     NOT NULL DEFAULT 'PENDING',                 -- 任务状态：PENDING / RUNNING / COMPLETED / FAILED
    error_message   TEXT,                                                        -- 任务级错误信息
    started_at      TIMESTAMP,                                                  -- 开始时间
    completed_at    TIMESTAMP,                                                  -- 完成时间
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP,                  -- 创建时间
    updated_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP                   -- 更新时间
);

CREATE INDEX IF NOT EXISTS idx_analysis_task_status ON analysis_task(task_status);
CREATE INDEX IF NOT EXISTS idx_analysis_task_created_at ON analysis_task(created_at DESC);

-- 3. 错误日志表：记录每个 SQL 解析失败的详细信息
CREATE TABLE IF NOT EXISTS analysis_error_log (
    id              BIGSERIAL       PRIMARY KEY,                                -- 主键 ID
    task_id         VARCHAR(64)     NOT NULL,                                   -- 所属任务 ID
    sql_text        TEXT            NOT NULL,                                   -- 原始 SQL 文本（截断至 4000 字符）
    sql_md5         VARCHAR(64),                                                -- 规范化 SQL MD5
    error_type      VARCHAR(64)     NOT NULL,                                   -- 错误类型：AI_TIMEOUT / AI_PARSE_ERROR / SQL_EMPTY / DB_ERROR / UNKNOWN
    error_message   TEXT            NOT NULL,                                   -- 详细错误信息
    stack_trace     TEXT,                                                        -- 异常堆栈（可选，调试用）
    retry_count     INT             NOT NULL DEFAULT 0,                         -- 已重试次数
    max_retry       INT             NOT NULL DEFAULT 3,                         -- 最大重试次数
    retry_status    VARCHAR(32)     NOT NULL DEFAULT 'PENDING',                 -- 重试状态：PENDING / RETRYING / RESOLVED / ABANDONED
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP,                  -- 创建时间
    updated_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP                   -- 更新时间
);

CREATE INDEX IF NOT EXISTS idx_error_log_task_id ON analysis_error_log(task_id);
CREATE INDEX IF NOT EXISTS idx_error_log_retry_status ON analysis_error_log(retry_status);
CREATE INDEX IF NOT EXISTS idx_error_log_created_at ON analysis_error_log(created_at DESC);

-- 4. 流程状态节点表：记录 Spring AI Graph 流程中每个节点的执行状态
CREATE TABLE IF NOT EXISTS analysis_flow_node (
    id              BIGSERIAL       PRIMARY KEY,                                -- 主键 ID
    task_id         VARCHAR(64)     NOT NULL,                                   -- 所属任务 ID
    analysis_id     BIGINT,                                                     -- 关联分析记录 ID
    node_name       VARCHAR(128)    NOT NULL,                                   -- 流程节点名称（如：SQL_NORMALIZE / EXTRACT_TABLES / AI_ANALYZE / PERSIST）
    node_status     VARCHAR(32)     NOT NULL DEFAULT 'PENDING',                 -- 节点状态：PENDING / RUNNING / COMPLETED / FAILED / SKIPPED
    node_order      INT             NOT NULL DEFAULT 0,                         -- 节点执行顺序
    input_data      TEXT,                                                        -- 节点输入摘要（JSON）
    output_data     TEXT,                                                        -- 节点输出摘要（JSON）
    error_message   TEXT,                                                        -- 节点错误信息
    started_at      TIMESTAMP,                                                  -- 节点开始时间
    completed_at    TIMESTAMP,                                                  -- 节点完成时间
    duration_ms     BIGINT,                                                     -- 执行耗时（毫秒）
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP                   -- 创建时间
);

CREATE INDEX IF NOT EXISTS idx_flow_node_task_id ON analysis_flow_node(task_id);
CREATE INDEX IF NOT EXISTS idx_flow_node_analysis_id ON analysis_flow_node(analysis_id);
