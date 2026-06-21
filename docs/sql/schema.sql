-- ============================================================
-- SQL 血缘分析平台 数据库表结构（v3 完整版）
-- 数据库：PostgreSQL 16
-- Schema：所有系统表统一存放在 `lineage` schema 下
-- 说明：重构后唯一 DDL 文件，覆盖血缘分析、数据源管理、
--       流程跟踪、错误日志、字段缓存、采集任务、人工审核等全部功能
--       所有表位于 lineage schema 下，与业务表物理隔离
-- ============================================================
-- 使用方式：
--   psql -U <user> -d <db> -f schema.sql
--   psql -U <user> -d <db> -f iam-migration.sql
--   Docker：postgres 容器 initdb 按序挂载 01-schema.sql + 02-iam.sql
-- ============================================================

BEGIN;

-- ============================================================
-- 0. Schema 定义
-- ============================================================
CREATE SCHEMA IF NOT EXISTS lineage;

-- 设置当前会话的搜索路径，后续 CREATE TABLE 不需要重复写 lineage.
-- 但在 COMMENT ON 和 REFERENCES 中仍需显式指定 schema 以确保可读性
SET search_path TO lineage, public;

-- ============================================================
-- 第一章：配置与基础表
-- ============================================================

-- ------------------------------------------------------------
-- 1.1 数据源表：记录用户配置的数据库连接信息
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.datasource (
    id                BIGSERIAL     PRIMARY KEY,
    name              VARCHAR(128)  NOT NULL,
    type              VARCHAR(32)   NOT NULL,
    host              VARCHAR(256)  NOT NULL,
    port              INTEGER       NOT NULL,
    database_name     VARCHAR(128),
    username          VARCHAR(128),
    password          VARCHAR(512),
    properties_json   TEXT,
    status            VARCHAR(16)   NOT NULL DEFAULT 'ONLINE',
    last_sync_at      TIMESTAMP,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.datasource IS '数据源：记录用户配置的数据库连接信息';
COMMENT ON COLUMN lineage.datasource.id IS '主键 ID';
COMMENT ON COLUMN lineage.datasource.name IS '数据源名称，用于前端展示（如"生产库-PG"、"分析库-CK"）';
COMMENT ON COLUMN lineage.datasource.type IS '数据库类型：PostgreSQL / MySQL / ClickHouse / Oracle / SQLServer';
COMMENT ON COLUMN lineage.datasource.host IS '连接地址（IP 或域名）';
COMMENT ON COLUMN lineage.datasource.port IS '连接端口';
COMMENT ON COLUMN lineage.datasource.database_name IS '数据库名';
COMMENT ON COLUMN lineage.datasource.username IS '连接用户名';
COMMENT ON COLUMN lineage.datasource.password IS '连接密码（AES 加密存储）';
COMMENT ON COLUMN lineage.datasource.properties_json IS '扩展连接属性 JSON（如 ssl=true, charset=utf8）';
COMMENT ON COLUMN lineage.datasource.status IS '状态：ONLINE=在线, OFFLINE=离线, ERROR=连接异常';
COMMENT ON COLUMN lineage.datasource.last_sync_at IS '最后一次成功同步元数据的时间';
COMMENT ON COLUMN lineage.datasource.created_at IS '创建时间';
COMMENT ON COLUMN lineage.datasource.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_datasource_type ON lineage.datasource(type);
CREATE INDEX IF NOT EXISTS idx_datasource_status ON lineage.datasource(status);

-- ------------------------------------------------------------
-- 1.2 表元数据表：从数据源同步的表/视图结构定义，
--    供传统解析器和 AI 进行 schema 消歧和 SELECT * 展开
--    关键字段：datasource_id 关联到具体数据源，schema_name 标识所属 schema
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.table_metadata (
    id                BIGSERIAL     PRIMARY KEY,
    datasource_id     BIGINT        NOT NULL REFERENCES lineage.datasource(id) ON DELETE CASCADE,
    schema_name       VARCHAR(128)  NOT NULL DEFAULT 'public',
    table_name        VARCHAR(256)  NOT NULL,
    table_type        VARCHAR(32)   NOT NULL DEFAULT 'TABLE',
    columns_json      TEXT          NOT NULL,
    primary_keys      TEXT,
    foreign_keys      TEXT,
    index_info        TEXT,
    table_comment     VARCHAR(512),
    ddl_text          TEXT,
    sql_hash          VARCHAR(64),
    sync_status       VARCHAR(16)   NOT NULL DEFAULT 'SYNCED',
    sync_error        TEXT,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(datasource_id, schema_name, table_name)
);

COMMENT ON TABLE lineage.table_metadata IS '表元数据：从数据源同步的表/视图结构定义';
COMMENT ON COLUMN lineage.table_metadata.id IS '主键 ID';
COMMENT ON COLUMN lineage.table_metadata.datasource_id IS '关联数据源 ID，对应 lineage.datasource.id';
COMMENT ON COLUMN lineage.table_metadata.schema_name IS 'Schema 名（如 public, dbo, dw）';
COMMENT ON COLUMN lineage.table_metadata.table_name IS '表名';
COMMENT ON COLUMN lineage.table_metadata.table_type IS '类型：TABLE=普通表, VIEW=视图, MATERIALIZED_VIEW=物化视图, FOREIGN=外表';
COMMENT ON COLUMN lineage.table_metadata.columns_json IS '列定义 JSON 数组：[{"name":"id","type":"bigint","nullable":false,"comment":"主键"}]';
COMMENT ON COLUMN lineage.table_metadata.primary_keys IS '主键列名 JSON 数组：["id"]';
COMMENT ON COLUMN lineage.table_metadata.foreign_keys IS '外键 JSON 数组：[{"columns":["dept_id"],"refTable":"dept","refColumns":["id"]}]';
COMMENT ON COLUMN lineage.table_metadata.index_info IS '索引信息 JSON：[{"name":"idx_name","columns":["name"],"unique":false}]';
COMMENT ON COLUMN lineage.table_metadata.table_comment IS '表注释';
COMMENT ON COLUMN lineage.table_metadata.ddl_text IS '原始 DDL 语句（可选，用于变更对比）';
COMMENT ON COLUMN lineage.table_metadata.sql_hash IS 'DDL 内容的 SHA256 哈希值（用于检测表结构变更）';
COMMENT ON COLUMN lineage.table_metadata.sync_status IS '同步状态：SYNCED=已同步, PENDING=待同步, ERROR=同步失败, DEPRECATED=已废弃';
COMMENT ON COLUMN lineage.table_metadata.sync_error IS '同步错误信息';
COMMENT ON COLUMN lineage.table_metadata.created_at IS '创建时间';
COMMENT ON COLUMN lineage.table_metadata.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_table_metadata_datasource ON lineage.table_metadata(datasource_id);
CREATE INDEX IF NOT EXISTS idx_table_metadata_table_name ON lineage.table_metadata(table_name);
CREATE INDEX IF NOT EXISTS idx_table_metadata_sync_status ON lineage.table_metadata(sync_status);
CREATE INDEX IF NOT EXISTS idx_table_metadata_ds_schema ON lineage.table_metadata(datasource_id, schema_name);

-- ------------------------------------------------------------
-- 1.3 基线元数据表：存储从数据库手工导入的存量表/视图定义，
--    供 AI 血缘分析注入上下文。与分析节点表物理分离，职责清晰
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.ingested_table (
    id                BIGSERIAL     PRIMARY KEY,
    table_name        VARCHAR(255)  NOT NULL,
    alias             VARCHAR(255),
    table_type        VARCHAR(50)   NOT NULL DEFAULT 'TABLE',
    columns           TEXT          NOT NULL,
    schema_name       VARCHAR(128),
    source            VARCHAR(255),
    datasource_id     BIGINT        REFERENCES lineage.datasource(id),
    database_name     VARCHAR(128),
    created_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.ingested_table IS '基线元数据：从数据库手工导入的存量表/视图定义';
COMMENT ON COLUMN lineage.ingested_table.id IS '主键 ID';
COMMENT ON COLUMN lineage.ingested_table.table_name IS '表名';
COMMENT ON COLUMN lineage.ingested_table.alias IS '别名';
COMMENT ON COLUMN lineage.ingested_table.table_type IS '表类型：TABLE=普通表, VIEW=视图, MATERIALIZED_VIEW=物化视图';
COMMENT ON COLUMN lineage.ingested_table.columns IS '列定义 JSON：[{"name":"a","type":"int","comment":"编号"}]';
COMMENT ON COLUMN lineage.ingested_table.schema_name IS '模式名（如 public、dbo、ods）';
COMMENT ON COLUMN lineage.ingested_table.source IS '来源描述：手动导入 / 数据库连接';
COMMENT ON COLUMN lineage.ingested_table.datasource_id IS '关联数据源 ID，对应 lineage.datasource.id';
COMMENT ON COLUMN lineage.ingested_table.database_name IS '数据库名';
COMMENT ON COLUMN lineage.ingested_table.created_at IS '创建时间';
COMMENT ON COLUMN lineage.ingested_table.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_ingested_table_name ON lineage.ingested_table(table_name);
CREATE INDEX IF NOT EXISTS idx_ingested_table_type ON lineage.ingested_table(table_type);
CREATE INDEX IF NOT EXISTS idx_ingested_datasource ON lineage.ingested_table(datasource_id);

-- ============================================================
-- 第二章：血缘分析核心表
-- ============================================================

-- ------------------------------------------------------------
-- 2.1 批处理任务表：记录一次批量导入或多 SQL 分析的整体状态
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.analysis_task (
    id                BIGSERIAL     PRIMARY KEY,
    task_id           VARCHAR(64)   NOT NULL UNIQUE,
    task_name         VARCHAR(255),
    total_count       INTEGER       NOT NULL DEFAULT 0,
    success_count     INTEGER       NOT NULL DEFAULT 0,
    failed_count      INTEGER       NOT NULL DEFAULT 0,
    skipped_count     INTEGER       NOT NULL DEFAULT 0,
    task_status       VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    error_message     TEXT,
    started_at        TIMESTAMP,
    completed_at      TIMESTAMP,
    created_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.analysis_task IS '批处理任务：记录一次批量导入或多 SQL 分析的整体状态';
COMMENT ON COLUMN lineage.analysis_task.id IS '主键 ID';
COMMENT ON COLUMN lineage.analysis_task.task_id IS '任务唯一标识（UUID 格式）';
COMMENT ON COLUMN lineage.analysis_task.task_name IS '任务名称（如 Excel 文件名、导入批次名）';
COMMENT ON COLUMN lineage.analysis_task.total_count IS '总 SQL 条数';
COMMENT ON COLUMN lineage.analysis_task.success_count IS '成功条数';
COMMENT ON COLUMN lineage.analysis_task.failed_count IS '失败条数';
COMMENT ON COLUMN lineage.analysis_task.skipped_count IS '跳过条数（已去重）';
COMMENT ON COLUMN lineage.analysis_task.task_status IS '任务状态：PENDING=待处理, RUNNING=运行中, COMPLETED=已完成, FAILED=已失败';
COMMENT ON COLUMN lineage.analysis_task.error_message IS '任务级错误信息';
COMMENT ON COLUMN lineage.analysis_task.started_at IS '任务开始时间';
COMMENT ON COLUMN lineage.analysis_task.completed_at IS '任务完成时间';
COMMENT ON COLUMN lineage.analysis_task.created_at IS '创建时间';
COMMENT ON COLUMN lineage.analysis_task.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_analysis_task_status ON lineage.analysis_task(task_status);
CREATE INDEX IF NOT EXISTS idx_analysis_task_created_at ON lineage.analysis_task(created_at DESC);

-- ------------------------------------------------------------
-- 2.2 血缘分析记录表：存储每次分析的原始 SQL、摘要、置信度
--    及传统解析器和 AI 的原始输出，支持审计追溯
--    关联 datasource 实现 datasource.schema.table 三级血缘
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.lineage_analysis (
    id                  BIGSERIAL     PRIMARY KEY,
    original_sql        TEXT          NOT NULL,
    summary             TEXT,
    raw_response        TEXT,
    sql_type            VARCHAR(20),
    sql_md5             VARCHAR(64),
    task_id             VARCHAR(64),
    flow_state          VARCHAR(32)   DEFAULT 'COMPLETED',
    analyze_mode        VARCHAR(16)   DEFAULT 'AI_ONLY',
    confidence          VARCHAR(32)   DEFAULT 'AI_MEDIUM',
    parse_source        VARCHAR(32)   DEFAULT 'ai',
    datasource_id       BIGINT        REFERENCES lineage.datasource(id),
    parser_raw_json     TEXT,
    ai_raw_response     TEXT,
    parse_duration_ms   BIGINT        DEFAULT 0,
    ai_duration_ms      BIGINT        DEFAULT 0,
    fusion_duration_ms  BIGINT        DEFAULT 0,
    created_at          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.lineage_analysis IS '血缘分析主记录：存储每次分析的原始 SQL、摘要、置信度及解析原始输出';
COMMENT ON COLUMN lineage.lineage_analysis.id IS '主键 ID';
COMMENT ON COLUMN lineage.lineage_analysis.original_sql IS '原始 SQL 语句';
COMMENT ON COLUMN lineage.lineage_analysis.summary IS '血缘分析摘要';
COMMENT ON COLUMN lineage.lineage_analysis.raw_response IS 'AI 原始响应 JSON';
COMMENT ON COLUMN lineage.lineage_analysis.sql_type IS 'SQL 类型：DDL=数据定义, DML=数据操作, DQL=数据查询';
COMMENT ON COLUMN lineage.lineage_analysis.sql_md5 IS '规范化 SQL 的 MD5 值，用于去重检查';
COMMENT ON COLUMN lineage.lineage_analysis.task_id IS '所属批处理任务 ID';
COMMENT ON COLUMN lineage.lineage_analysis.flow_state IS '流程状态：PENDING=待处理, RUNNING=运行中, COMPLETED=已完成, FAILED=已失败';
COMMENT ON COLUMN lineage.lineage_analysis.analyze_mode IS '分析模式：AI_ONLY=仅AI, PARSER_ONLY=仅传统解析器, HYBRID=混合';
COMMENT ON COLUMN lineage.lineage_analysis.confidence IS '整体置信度：HYBRID=混合高置信, PARSER_HIGH=解析器高置信, PARSER_MEDIUM=解析器中等, AI_HIGH=AI高置信, AI_MEDIUM=AI中等, AI_LOW=AI低置信, CONFLICT=结果冲突';
COMMENT ON COLUMN lineage.lineage_analysis.parse_source IS '最终采用的解析来源：parser=传统解析器, ai=AI模型, hybrid=混合, manual=人工';
COMMENT ON COLUMN lineage.lineage_analysis.datasource_id IS '关联数据源 ID，用于确定 datasource.schema.table 三级标识中的 datasource';
COMMENT ON COLUMN lineage.lineage_analysis.parser_raw_json IS '传统解析器原始输出 JSON，用于审计回放';
COMMENT ON COLUMN lineage.lineage_analysis.ai_raw_response IS 'AI 模型原始响应内容，用于审计和提示词调优';
COMMENT ON COLUMN lineage.lineage_analysis.parse_duration_ms IS '传统解析耗时（毫秒）';
COMMENT ON COLUMN lineage.lineage_analysis.ai_duration_ms IS 'AI 分析耗时（毫秒）';
COMMENT ON COLUMN lineage.lineage_analysis.fusion_duration_ms IS '结果融合耗时（毫秒）';
COMMENT ON COLUMN lineage.lineage_analysis.created_at IS '创建时间';

CREATE INDEX IF NOT EXISTS idx_lineage_analysis_sql_md5 ON lineage.lineage_analysis(sql_md5);
CREATE INDEX IF NOT EXISTS idx_lineage_analysis_task_id ON lineage.lineage_analysis(task_id);
CREATE INDEX IF NOT EXISTS idx_analysis_analyze_mode ON lineage.lineage_analysis(analyze_mode);
CREATE INDEX IF NOT EXISTS idx_analysis_confidence ON lineage.lineage_analysis(confidence);
CREATE INDEX IF NOT EXISTS idx_analysis_datasource ON lineage.lineage_analysis(datasource_id);
CREATE INDEX IF NOT EXISTS idx_analysis_parse_source ON lineage.lineage_analysis(parse_source);
CREATE INDEX IF NOT EXISTS idx_analysis_created_at ON lineage.lineage_analysis(created_at DESC);

-- ------------------------------------------------------------
-- 2.3 血缘表节点表：存储分析结果中的源表和目标表信息
--    使用 datasource_id + schema_name + table_name 三级标识
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.lineage_table_node (
    id                BIGSERIAL     PRIMARY KEY,
    analysis_id       BIGINT        NOT NULL REFERENCES lineage.lineage_analysis(id) ON DELETE CASCADE,
    table_name        VARCHAR(255)  NOT NULL,
    alias             VARCHAR(255),
    node_type         VARCHAR(50)   NOT NULL,
    columns           TEXT,
    statement_index   INT,
    source_sql_snippet TEXT,
    sql_offset_start  INT,
    sql_offset_end    INT,
    datasource_id     BIGINT        REFERENCES lineage.datasource(id),
    schema_name       VARCHAR(128)  DEFAULT 'public',
    database_name     VARCHAR(128),
    table_comment     VARCHAR(512),
    created_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.lineage_table_node IS '血缘表节点：分析结果中涉及的源表和目标表，使用 datasource_id+schema_name+table_name 三级标识';
COMMENT ON COLUMN lineage.lineage_table_node.id IS '主键 ID';
COMMENT ON COLUMN lineage.lineage_table_node.analysis_id IS '所属分析记录 ID';
COMMENT ON COLUMN lineage.lineage_table_node.table_name IS '表名';
COMMENT ON COLUMN lineage.lineage_table_node.alias IS '别名（AS 子句中的别名）';
COMMENT ON COLUMN lineage.lineage_table_node.node_type IS '节点类型：source=源表, target=目标表';
COMMENT ON COLUMN lineage.lineage_table_node.columns IS '涉及的列名列表（逗号分隔）';
COMMENT ON COLUMN lineage.lineage_table_node.statement_index IS '产生该节点的 SQL 语句序号（0-based，多语句脚本）';
COMMENT ON COLUMN lineage.lineage_table_node.source_sql_snippet IS '所属 SQL 语句全文或片段（持久化截断）';
COMMENT ON COLUMN lineage.lineage_table_node.sql_offset_start IS '节点关键字在 original_sql 中的起始字符偏移（闭区间）';
COMMENT ON COLUMN lineage.lineage_table_node.sql_offset_end IS '节点关键字在 original_sql 中的结束字符偏移（开区间）';
COMMENT ON COLUMN lineage.lineage_table_node.datasource_id IS '关联数据源 ID，对应 lineage.datasource.id';
COMMENT ON COLUMN lineage.lineage_table_node.schema_name IS '表所在的 Schema（如 public, ods, dwd, dws, ads）';
COMMENT ON COLUMN lineage.lineage_table_node.database_name IS '表所在的数据库（跨库查询时使用）';
COMMENT ON COLUMN lineage.lineage_table_node.table_comment IS '表注释';
COMMENT ON COLUMN lineage.lineage_table_node.created_at IS '创建时间';

CREATE INDEX IF NOT EXISTS idx_lineage_table_node_analysis_id ON lineage.lineage_table_node(analysis_id);
CREATE INDEX IF NOT EXISTS idx_node_datasource ON lineage.lineage_table_node(datasource_id);
CREATE INDEX IF NOT EXISTS idx_node_schema ON lineage.lineage_table_node(schema_name);

-- ------------------------------------------------------------
-- 2.4 血缘字段关系表：存储字段级别的数据流向关系，
--    包含置信度和转换表达式详情
--    source_table/target_table 使用 schema.table 格式存储
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.lineage_relation (
    id                  BIGSERIAL     PRIMARY KEY,
    analysis_id         BIGINT        NOT NULL REFERENCES lineage.lineage_analysis(id) ON DELETE CASCADE,
    source_table        VARCHAR(255)  NOT NULL,
    source_column       VARCHAR(255),
    target_table        VARCHAR(255)  NOT NULL,
    target_column       VARCHAR(255),
    relation_type       VARCHAR(50),
    confidence          VARCHAR(32)   DEFAULT 'PARSER_HIGH',
    parse_source        VARCHAR(32)   DEFAULT 'parser',
    expression_detail   TEXT,
    relation_sub_type   VARCHAR(32),
    created_at          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.lineage_relation IS '血缘字段关系：字段级别的数据流向映射，source_table/target_table 使用 schema.table 格式存储';
COMMENT ON COLUMN lineage.lineage_relation.id IS '主键 ID';
COMMENT ON COLUMN lineage.lineage_relation.analysis_id IS '所属分析记录 ID';
COMMENT ON COLUMN lineage.lineage_relation.source_table IS '源表名（建议使用 schema.table 格式）';
COMMENT ON COLUMN lineage.lineage_relation.source_column IS '源列名';
COMMENT ON COLUMN lineage.lineage_relation.target_table IS '目标表名（建议使用 schema.table 格式）';
COMMENT ON COLUMN lineage.lineage_relation.target_column IS '目标列名';
COMMENT ON COLUMN lineage.lineage_relation.relation_type IS '关系类型：select=选择, join=连接, where=过滤, insert=插入, update=更新, delete=删除, expression=表达式';
COMMENT ON COLUMN lineage.lineage_relation.confidence IS '本条关系的置信度：HYBRID / PARSER_HIGH / PARSER_MEDIUM / AI_HIGH / AI_MEDIUM / AI_LOW / CONFLICT';
COMMENT ON COLUMN lineage.lineage_relation.parse_source IS '本条关系的解析来源：parser=传统解析器, ai=AI模型, hybrid=混合, manual=人工';
COMMENT ON COLUMN lineage.lineage_relation.expression_detail IS '转换表达式详情（如 "SUM(amount) * 0.95", "CASE WHEN ..."）';
COMMENT ON COLUMN lineage.lineage_relation.relation_sub_type IS '子类型：direct=直接映射, expression=表达式, aggregate=聚合, window=窗口函数, case_when=条件分支, udf=自定义函数, constant=常量';
COMMENT ON COLUMN lineage.lineage_relation.created_at IS '创建时间';

CREATE INDEX IF NOT EXISTS idx_lineage_relation_analysis_id ON lineage.lineage_relation(analysis_id);
CREATE INDEX IF NOT EXISTS idx_relation_confidence ON lineage.lineage_relation(confidence);
CREATE INDEX IF NOT EXISTS idx_relation_parse_source ON lineage.lineage_relation(parse_source);
CREATE INDEX IF NOT EXISTS idx_relation_sub_type ON lineage.lineage_relation(relation_sub_type);

-- ============================================================
-- 第三章：流程跟踪与错误管理表
-- ============================================================

-- ------------------------------------------------------------
-- 3.1 错误日志表：记录每个 SQL 解析失败的详细信息，支持重试
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.analysis_error_log (
    id                BIGSERIAL     PRIMARY KEY,
    task_id           VARCHAR(64)   NOT NULL,
    sql_text          TEXT          NOT NULL,
    sql_md5           VARCHAR(64),
    error_type        VARCHAR(64)   NOT NULL,
    error_message     TEXT          NOT NULL,
    stack_trace       TEXT,
    retry_count       INTEGER       NOT NULL DEFAULT 0,
    max_retry         INTEGER       NOT NULL DEFAULT 3,
    retry_status      VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    analyze_mode      VARCHAR(16),
    parse_source      VARCHAR(32),
    created_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.analysis_error_log IS '错误日志：记录每个 SQL 解析失败的详细信息，支持重试管理';
COMMENT ON COLUMN lineage.analysis_error_log.id IS '主键 ID';
COMMENT ON COLUMN lineage.analysis_error_log.task_id IS '所属任务 ID';
COMMENT ON COLUMN lineage.analysis_error_log.sql_text IS '原始 SQL 文本';
COMMENT ON COLUMN lineage.analysis_error_log.sql_md5 IS '规范化 SQL 的 MD5 值';
COMMENT ON COLUMN lineage.analysis_error_log.error_type IS '错误类型：AI_TIMEOUT=AI超时, AI_PARSE_ERROR=AI响应解析失败, SQL_EMPTY=SQL为空, DB_ERROR=数据库错误, UNKNOWN=未知, GRAPH_ERROR=流程错误';
COMMENT ON COLUMN lineage.analysis_error_log.error_message IS '详细错误信息';
COMMENT ON COLUMN lineage.analysis_error_log.stack_trace IS '异常堆栈信息（可选，调试用）';
COMMENT ON COLUMN lineage.analysis_error_log.retry_count IS '已重试次数';
COMMENT ON COLUMN lineage.analysis_error_log.max_retry IS '最大重试次数（默认 3 次）';
COMMENT ON COLUMN lineage.analysis_error_log.retry_status IS '重试状态：PENDING=待重试, RETRYING=重试中, RESOLVED=已解决, ABANDONED=已放弃';
COMMENT ON COLUMN lineage.analysis_error_log.analyze_mode IS '失败时的分析模式：AI_ONLY / PARSER_ONLY / HYBRID';
COMMENT ON COLUMN lineage.analysis_error_log.parse_source IS '失败时的解析来源';
COMMENT ON COLUMN lineage.analysis_error_log.created_at IS '创建时间';
COMMENT ON COLUMN lineage.analysis_error_log.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_error_log_task_id ON lineage.analysis_error_log(task_id);
CREATE INDEX IF NOT EXISTS idx_error_log_retry_status ON lineage.analysis_error_log(retry_status);
CREATE INDEX IF NOT EXISTS idx_error_log_created_at ON lineage.analysis_error_log(created_at DESC);

-- ------------------------------------------------------------
-- 3.2 流程状态节点表：记录 Spring AI Graph 流程中每个节点的执行状态
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.analysis_flow_node (
    id                BIGSERIAL     PRIMARY KEY,
    task_id           VARCHAR(64)   NOT NULL,
    analysis_id       BIGINT,
    node_name         VARCHAR(128)  NOT NULL,
    node_status       VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    node_order        INTEGER       NOT NULL DEFAULT 0,
    input_data        TEXT,
    output_data       TEXT,
    error_message     TEXT,
    started_at        TIMESTAMP,
    completed_at      TIMESTAMP,
    duration_ms       BIGINT,
    created_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.analysis_flow_node IS '流程节点：Spring AI Graph 流程中每个节点的执行状态和耗时';
COMMENT ON COLUMN lineage.analysis_flow_node.id IS '主键 ID';
COMMENT ON COLUMN lineage.analysis_flow_node.task_id IS '所属任务 ID';
COMMENT ON COLUMN lineage.analysis_flow_node.analysis_id IS '关联分析记录 ID';
COMMENT ON COLUMN lineage.analysis_flow_node.node_name IS '流程节点名称（如 SQL_NORMALIZE / EXTRACT_TABLES / AI_ANALYZE / PERSIST）';
COMMENT ON COLUMN lineage.analysis_flow_node.node_status IS '节点状态：PENDING=待执行, RUNNING=执行中, COMPLETED=已完成, FAILED=已失败, SKIPPED=已跳过';
COMMENT ON COLUMN lineage.analysis_flow_node.node_order IS '节点执行顺序';
COMMENT ON COLUMN lineage.analysis_flow_node.input_data IS '节点输入摘要（JSON 格式）';
COMMENT ON COLUMN lineage.analysis_flow_node.output_data IS '节点输出摘要（JSON 格式）';
COMMENT ON COLUMN lineage.analysis_flow_node.error_message IS '节点错误信息';
COMMENT ON COLUMN lineage.analysis_flow_node.started_at IS '节点开始时间';
COMMENT ON COLUMN lineage.analysis_flow_node.completed_at IS '节点完成时间';
COMMENT ON COLUMN lineage.analysis_flow_node.duration_ms IS '执行耗时（毫秒）';
COMMENT ON COLUMN lineage.analysis_flow_node.created_at IS '创建时间';

CREATE INDEX IF NOT EXISTS idx_flow_node_task_id ON lineage.analysis_flow_node(task_id);
CREATE INDEX IF NOT EXISTS idx_flow_node_analysis_id ON lineage.analysis_flow_node(analysis_id);

-- ------------------------------------------------------------
-- 3.3 MQ 消费台账：保证 SQL 分析消息幂等消费与超时重发
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.lineage_mq_consume_log (
    id                BIGSERIAL     PRIMARY KEY,
    task_id           VARCHAR(64)   NOT NULL,
    sql_index         INTEGER       NOT NULL,
    sql_text          TEXT,
    enable_ai         BOOLEAN       DEFAULT TRUE,
    consume_status    VARCHAR(16)   NOT NULL DEFAULT 'PROCESSING',
    mq_msg_id         VARCHAR(128),
    retry_count       INTEGER       NOT NULL DEFAULT 0,
    started_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at      TIMESTAMP,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_mq_consume_task_sql UNIQUE (task_id, sql_index)
);

COMMENT ON TABLE lineage.lineage_mq_consume_log IS 'MQ 消费台账：记录每条 SQL 消息的处理状态，用于幂等与超时重发';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.id IS '主键 ID';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.task_id IS '批次任务 ID';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.sql_index IS 'SQL 在批次中的索引';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.sql_text IS 'SQL 文本（重发时使用）';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.enable_ai IS '是否启用 AI 分析';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.consume_status IS '消费状态：PROCESSING=处理中, COMPLETED=已完成, FAILED=已失败';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.mq_msg_id IS '最近一次 RocketMQ 消息 ID';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.retry_count IS '超时重发次数';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.started_at IS '本次处理开始时间';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.completed_at IS '处理完成时间';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.created_at IS '创建时间';
COMMENT ON COLUMN lineage.lineage_mq_consume_log.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_mq_consume_status_started ON lineage.lineage_mq_consume_log(consume_status, started_at);

-- ============================================================
-- 第四章：缓存与辅助表
-- ============================================================

-- ------------------------------------------------------------
-- 4.1 字段级血缘缓存表：缓存字段映射关系，
--    加速影响分析和溯源分析查询。带热点统计，支持 LRU 淘汰
--    source_table/target_table 使用 schema.table 格式
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.column_lineage_cache (
    id                BIGSERIAL     PRIMARY KEY,
    source_table      VARCHAR(256)  NOT NULL,
    source_column     VARCHAR(128)  NOT NULL,
    target_table      VARCHAR(256)  NOT NULL,
    target_column     VARCHAR(128)  NOT NULL,
    analysis_id       BIGINT,
    datasource_id     BIGINT        REFERENCES lineage.datasource(id),
    confidence        VARCHAR(32)   NOT NULL DEFAULT 'PARSER_HIGH',
    parse_source      VARCHAR(32)   NOT NULL DEFAULT 'parser',
    relation_type     VARCHAR(32),
    expr_detail       TEXT,
    relation_path     TEXT,
    graph_distance    INTEGER       DEFAULT 1,
    hit_count         INTEGER       NOT NULL DEFAULT 1,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(source_table, source_column, target_table, target_column)
);

COMMENT ON TABLE lineage.column_lineage_cache IS '字段级血缘缓存：缓存字段映射关系，加速影响分析和溯源分析查询';
COMMENT ON COLUMN lineage.column_lineage_cache.id IS '主键 ID';
COMMENT ON COLUMN lineage.column_lineage_cache.source_table IS '源表名（建议使用 schema.table 格式，如 public.orders）';
COMMENT ON COLUMN lineage.column_lineage_cache.source_column IS '源列名';
COMMENT ON COLUMN lineage.column_lineage_cache.target_table IS '目标表名（建议使用 schema.table 格式）';
COMMENT ON COLUMN lineage.column_lineage_cache.target_column IS '目标列名';
COMMENT ON COLUMN lineage.column_lineage_cache.analysis_id IS '来源分析记录 ID（可为空，手动录入时无来源）';
COMMENT ON COLUMN lineage.column_lineage_cache.datasource_id IS '所属数据源 ID，对应 lineage.datasource.id';
COMMENT ON COLUMN lineage.column_lineage_cache.confidence IS '置信度：HYBRID / PARSER_HIGH / PARSER_MEDIUM / AI_HIGH / AI_MEDIUM / AI_LOW / CONFLICT';
COMMENT ON COLUMN lineage.column_lineage_cache.parse_source IS '解析来源：parser=传统解析器, ai=AI模型, hybrid=混合, manual=人工';
COMMENT ON COLUMN lineage.column_lineage_cache.relation_type IS '关系类型：select / insert / expression / join';
COMMENT ON COLUMN lineage.column_lineage_cache.expr_detail IS '转换表达式详情（如 "SUM(amount) * 0.95"）';
COMMENT ON COLUMN lineage.column_lineage_cache.relation_path IS '多跳追踪路径（如 "t1.col -> cte.col -> t2.col"）';
COMMENT ON COLUMN lineage.column_lineage_cache.graph_distance IS '血缘图中的距离：1=直接映射, >1=经过中间表转换';
COMMENT ON COLUMN lineage.column_lineage_cache.hit_count IS '被查询命中次数，用于热点统计';
COMMENT ON COLUMN lineage.column_lineage_cache.created_at IS '创建时间';
COMMENT ON COLUMN lineage.column_lineage_cache.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_col_cache_source ON lineage.column_lineage_cache(source_table, source_column);
CREATE INDEX IF NOT EXISTS idx_col_cache_target ON lineage.column_lineage_cache(target_table, target_column);
CREATE INDEX IF NOT EXISTS idx_col_cache_confidence ON lineage.column_lineage_cache(confidence);
CREATE INDEX IF NOT EXISTS idx_col_cache_parse_source ON lineage.column_lineage_cache(parse_source);
CREATE INDEX IF NOT EXISTS idx_col_cache_hit ON lineage.column_lineage_cache(hit_count DESC);

-- ------------------------------------------------------------
-- 4.2 SQL 采集任务表：记录批量导入和采集的执行状态，
--    支持 SQL 文件、Excel、JSON、Git 仓库、查询日志等多种采集源
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.sql_collection_task (
    id                BIGSERIAL     PRIMARY KEY,
    datasource_id     BIGINT        REFERENCES lineage.datasource(id),
    task_name         VARCHAR(255)  NOT NULL,
    source_type       VARCHAR(32)   NOT NULL,
    file_url          TEXT,
    config_json       TEXT,
    total_sql_count   INTEGER       DEFAULT 0,
    analyzed_count    INTEGER       DEFAULT 0,
    failed_count      INTEGER       DEFAULT 0,
    task_status       VARCHAR(32)   NOT NULL DEFAULT 'PENDING',
    error_message     TEXT,
    started_at        TIMESTAMP,
    completed_at      TIMESTAMP,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.sql_collection_task IS 'SQL 采集任务：记录批量导入和采集的执行状态，支持多种采集源';
COMMENT ON COLUMN lineage.sql_collection_task.id IS '主键 ID';
COMMENT ON COLUMN lineage.sql_collection_task.datasource_id IS '关联数据源 ID（可为空，文件导入时无数据源）';
COMMENT ON COLUMN lineage.sql_collection_task.task_name IS '任务名称';
COMMENT ON COLUMN lineage.sql_collection_task.source_type IS '采集源类型：sql_file=SQL文件, excel=Excel, json=JSON, git=Git仓库, query_log=数据库查询日志, manual=手工输入';
COMMENT ON COLUMN lineage.sql_collection_task.file_url IS '文件路径或 URL';
COMMENT ON COLUMN lineage.sql_collection_task.config_json IS '采集配置 JSON';
COMMENT ON COLUMN lineage.sql_collection_task.total_sql_count IS '发现的 SQL 总数';
COMMENT ON COLUMN lineage.sql_collection_task.analyzed_count IS '已分析数';
COMMENT ON COLUMN lineage.sql_collection_task.failed_count IS '失败数';
COMMENT ON COLUMN lineage.sql_collection_task.task_status IS '任务状态：PENDING=待处理, RUNNING=运行中, COMPLETED=已完成, FAILED=已失败, PARTIAL=部分完成';
COMMENT ON COLUMN lineage.sql_collection_task.error_message IS '错误信息';
COMMENT ON COLUMN lineage.sql_collection_task.started_at IS '任务开始时间';
COMMENT ON COLUMN lineage.sql_collection_task.completed_at IS '任务完成时间';
COMMENT ON COLUMN lineage.sql_collection_task.created_at IS '创建时间';
COMMENT ON COLUMN lineage.sql_collection_task.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_collection_task_status ON lineage.sql_collection_task(task_status);
CREATE INDEX IF NOT EXISTS idx_collection_task_source ON lineage.sql_collection_task(source_type);
CREATE INDEX IF NOT EXISTS idx_collection_task_ds ON lineage.sql_collection_task(datasource_id);

-- ============================================================
-- 第五章：审核表
-- ============================================================

-- ------------------------------------------------------------
-- 5.1 人工审核记录表：传统引擎与 AI 结果冲突时，
--    记录冲突详情和人工审核的最终裁决
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineage.lineage_review (
    id                BIGSERIAL     PRIMARY KEY,
    analysis_id       BIGINT        NOT NULL REFERENCES lineage.lineage_analysis(id) ON DELETE CASCADE,
    conflict_json     TEXT          NOT NULL,
    review_status     VARCHAR(16)   NOT NULL DEFAULT 'PENDING',
    reviewed_by       VARCHAR(128),
    review_comment    TEXT,
    final_result      TEXT          NOT NULL,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at       TIMESTAMP
);

COMMENT ON TABLE lineage.lineage_review IS '人工审核记录：传统引擎与 AI 结果冲突时记录冲突详情和人工裁决';
COMMENT ON COLUMN lineage.lineage_review.id IS '主键 ID';
COMMENT ON COLUMN lineage.lineage_review.analysis_id IS '所属分析记录 ID';
COMMENT ON COLUMN lineage.lineage_review.conflict_json IS '冲突详情 JSON（解析器结果 vs AI 结果的差异）';
COMMENT ON COLUMN lineage.lineage_review.review_status IS '审核状态：PENDING=待审核, APPROVED=已通过, REJECTED=已驳回, PARTIAL=部分采纳';
COMMENT ON COLUMN lineage.lineage_review.reviewed_by IS '审核人（用户名）';
COMMENT ON COLUMN lineage.lineage_review.review_comment IS '审核意见';
COMMENT ON COLUMN lineage.lineage_review.final_result IS '审核最终确认的血缘结果 JSON';
COMMENT ON COLUMN lineage.lineage_review.created_at IS '创建时间';
COMMENT ON COLUMN lineage.lineage_review.reviewed_at IS '审核完成时间';

CREATE INDEX IF NOT EXISTS idx_review_analysis ON lineage.lineage_review(analysis_id);
CREATE INDEX IF NOT EXISTS idx_review_status ON lineage.lineage_review(review_status);

-- ============================================================
-- 第五章补充：系统通知
-- ============================================================

CREATE TABLE IF NOT EXISTS lineage.system_notification (
    id          BIGSERIAL     PRIMARY KEY,
    type        VARCHAR(32)   NOT NULL,
    title       VARCHAR(256)  NOT NULL,
    content     TEXT,
    is_read     BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.system_notification IS '系统通知：状态栏铃铛与告警中心';
COMMENT ON COLUMN lineage.system_notification.id IS '主键 ID';
COMMENT ON COLUMN lineage.system_notification.type IS '通知类型：CONFLICT_PENDING / IMPORT_COMPLETED / IMPORT_FAILED / SIDECAR_OFFLINE / KAFKA_OFFLINE / QUEUE_BACKLOG';
COMMENT ON COLUMN lineage.system_notification.title IS '通知标题';
COMMENT ON COLUMN lineage.system_notification.content IS '通知正文内容';
COMMENT ON COLUMN lineage.system_notification.is_read IS '是否已读';
COMMENT ON COLUMN lineage.system_notification.created_at IS '创建时间';
COMMENT ON COLUMN lineage.system_notification.updated_at IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_system_notification_read ON lineage.system_notification(is_read);
CREATE INDEX IF NOT EXISTS idx_system_notification_created ON lineage.system_notification(created_at DESC);

-- ------------------------------------------------------------
-- 5.x 系统配置表：全局可持久化设置（分析模式、AI 开关等）
-- ------------------------------------------------------------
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

-- ============================================================
-- 第六章：初始化数据
-- ============================================================

-- 插入内置演示数据源（仅在首次安装时）
INSERT INTO lineage.datasource (name, type, host, port, database_name, username, password, status)
SELECT '内置-演示数据源', 'PostgreSQL', 'localhost', 5432, 'bids', 'bids', 'bids', 'ONLINE'
WHERE NOT EXISTS (SELECT 1 FROM lineage.datasource WHERE name = '内置-演示数据源');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'analyze_mode', 'HYBRID', 'ENUM', '分析模式',
       '控制血缘分析主路径：HYBRID=解析器与 AI 融合；PARSER_ONLY=仅规则/Sidecar；AI_ONLY=仅大模型。',
       'parser'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'analyze_mode');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'enable_ai_enhance', 'true', 'BOOLEAN', 'AI 增强',
       '是否在混合模式下启用 AI 节点。关闭后跳过 ai_analyze，仅保留解析器结果。',
       'parser'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'enable_ai_enhance');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'parse_engine', 'auto', 'ENUM', '解析引擎',
       '首选 SQL 解析引擎：jSqlParser=内置；sqlGlot=Sidecar；auto=按方言自动选择。',
       'parser'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'parse_engine');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'flow_tracking_auto_refresh', 'false', 'BOOLEAN', '流程跟踪自动刷新',
       '开启后流程跟踪页每 10 秒自动拉取任务列表；关闭时需手动刷新。默认关闭。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'flow_tracking_auto_refresh');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'lineage_graph_wheel_zoom', 'false', 'BOOLEAN', '血缘图谱滚轮缩放',
       '开启后可在血缘图谱上使用鼠标滚轮缩放；关闭时仅能通过工具栏 +/- 按钮缩放。默认关闭。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'lineage_graph_wheel_zoom');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'lineage_graph_wheel_sensitivity', '1.0', 'STRING', '血缘图谱缩放灵敏度',
       '控制滚轮与工具栏放大/缩小按钮的缩放幅度，范围 0.3～3.0，默认 1.0；数值越大缩放越快。',
       'appearance'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'lineage_graph_wheel_sensitivity');

INSERT INTO lineage.system_config (config_key, config_value, value_type, label, description, category)
SELECT 'workspace_composer_enter_submit', 'false', 'BOOLEAN', 'Enter 键发送消息',
       '开启后 AI 工作区输入框按 Enter 发送消息（Shift+Enter 换行）；关闭时 Enter 仅换行，需点击发送按钮。默认关闭。',
       'ai'
WHERE NOT EXISTS (SELECT 1 FROM lineage.system_config WHERE config_key = 'workspace_composer_enter_submit');

-- Prompt 模板表（us_9_09）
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

-- ============================================================
-- 第七章：AI 智能化扩展表（原 V2.5 迁移，已并入 schema）
-- ============================================================

CREATE TABLE IF NOT EXISTS lineage.ai_suggestion_log (
    id                      BIGSERIAL PRIMARY KEY,
    analysis_id             BIGINT NOT NULL REFERENCES lineage.lineage_analysis(id),
    table_name              VARCHAR(512) NOT NULL,
    suggested_schema_json   TEXT,
    status                  VARCHAR(16) DEFAULT 'PENDING',
    gmt_create              TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    gmt_modified            TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.ai_suggestion_log IS 'AI 智能建模建议日志';
COMMENT ON COLUMN lineage.ai_suggestion_log.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_suggestion_log.analysis_id IS '关联分析记录 ID';
COMMENT ON COLUMN lineage.ai_suggestion_log.table_name IS 'AI 发现的未知表名';
COMMENT ON COLUMN lineage.ai_suggestion_log.suggested_schema_json IS 'AI 建议的完整 schema（JSON 格式）';
COMMENT ON COLUMN lineage.ai_suggestion_log.status IS '建议状态：PENDING 待确认 / CONFIRMED 已确认 / IGNORED 已忽略';
COMMENT ON COLUMN lineage.ai_suggestion_log.gmt_create IS '创建时间';
COMMENT ON COLUMN lineage.ai_suggestion_log.gmt_modified IS '更新时间';

CREATE TABLE IF NOT EXISTS lineage.ai_auto_fix_log (
    id                      BIGSERIAL PRIMARY KEY,
    conflict_analysis_id    BIGINT NOT NULL REFERENCES lineage.lineage_analysis(id),
    root_cause              TEXT,
    proposed_fix_json       TEXT,
    confidence              DECIMAL(5,2),
    fix_action              VARCHAR(16) DEFAULT 'PENDING',
    gmt_create              TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    gmt_modified            TIMESTAMP DEFAULT CURRENT_TIMESTAMP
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

CREATE TABLE IF NOT EXISTS lineage.realtime_sql_log (
    id              BIGSERIAL PRIMARY KEY,
    source          VARCHAR(128) NOT NULL,
    sql_text        TEXT NOT NULL,
    dialect         VARCHAR(32) DEFAULT 'postgres',
    latency_ms      INTEGER DEFAULT 0,
    capture_time    TIMESTAMP NOT NULL,
    analysis_id     BIGINT REFERENCES lineage.lineage_analysis(id),
    gmt_create      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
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

CREATE TABLE IF NOT EXISTS lineage.ai_mcp_config (
    id                  BIGSERIAL PRIMARY KEY,
    tool_name           VARCHAR(128) NOT NULL UNIQUE,
    description         TEXT,
    enabled             BOOLEAN DEFAULT TRUE,
    today_call_count    INTEGER DEFAULT 0,
    stats_date          DATE DEFAULT CURRENT_DATE,
    gmt_create          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    gmt_modified        TIMESTAMP DEFAULT CURRENT_TIMESTAMP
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

CREATE TABLE IF NOT EXISTS lineage.ai_mcp_stats (
    id              BIGSERIAL PRIMARY KEY,
    tool_name       VARCHAR(128) NOT NULL,
    call_count      INTEGER DEFAULT 0,
    stats_date      DATE NOT NULL,
    gmt_create      TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(tool_name, stats_date)
);

COMMENT ON TABLE lineage.ai_mcp_stats IS 'MCP Tool 调用统计历史';
COMMENT ON COLUMN lineage.ai_mcp_stats.id IS '主键 ID';
COMMENT ON COLUMN lineage.ai_mcp_stats.tool_name IS 'Tool 名称（如 analyze_lineage）';
COMMENT ON COLUMN lineage.ai_mcp_stats.call_count IS '当日调用次数';
COMMENT ON COLUMN lineage.ai_mcp_stats.stats_date IS '统计日期';
COMMENT ON COLUMN lineage.ai_mcp_stats.gmt_create IS '创建时间';

INSERT INTO lineage.ai_mcp_config (tool_name, description, enabled)
SELECT 'analyze_lineage', 'SQL 血缘分析 Tool', TRUE
WHERE NOT EXISTS (SELECT 1 FROM lineage.ai_mcp_config WHERE tool_name = 'analyze_lineage');

INSERT INTO lineage.ai_mcp_config (tool_name, description, enabled)
SELECT 'query_lineage', '查询血缘记录 Tool', TRUE
WHERE NOT EXISTS (SELECT 1 FROM lineage.ai_mcp_config WHERE tool_name = 'query_lineage');

INSERT INTO lineage.ai_mcp_config (tool_name, description, enabled)
SELECT 'impact_analysis', '影响分析 Tool', FALSE
WHERE NOT EXISTS (SELECT 1 FROM lineage.ai_mcp_config WHERE tool_name = 'impact_analysis');

INSERT INTO lineage.ai_mcp_config (tool_name, description, enabled)
SELECT 'trace_analysis', '溯源分析 Tool', FALSE
WHERE NOT EXISTS (SELECT 1 FROM lineage.ai_mcp_config WHERE tool_name = 'trace_analysis');

-- Schema 建模 RAG 案例库
CREATE TABLE IF NOT EXISTS lineage.schema_modeling_rag (
    id              BIGSERIAL PRIMARY KEY,
    analysis_id     BIGINT NOT NULL REFERENCES lineage.lineage_analysis(id),
    table_name      VARCHAR(512) NOT NULL,
    sql_md5         VARCHAR(32),
    schema_json     TEXT NOT NULL,
    outcome         VARCHAR(16) NOT NULL,
    source_tables   TEXT,
    gmt_create      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    gmt_modified    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE lineage.schema_modeling_rag IS 'Schema 智能建模 RAG 案例库';
COMMENT ON COLUMN lineage.schema_modeling_rag.id IS '主键 ID';
COMMENT ON COLUMN lineage.schema_modeling_rag.analysis_id IS '来源分析记录 ID';
COMMENT ON COLUMN lineage.schema_modeling_rag.table_name IS '建模目标表名';
COMMENT ON COLUMN lineage.schema_modeling_rag.sql_md5 IS 'SQL 文本 MD5 指纹';
COMMENT ON COLUMN lineage.schema_modeling_rag.schema_json IS '最终或建议的 schema JSON';
COMMENT ON COLUMN lineage.schema_modeling_rag.outcome IS '结果：CONFIRMED 已确认 / IGNORED 已忽略 / CORRECTED 用户修正后确认';
COMMENT ON COLUMN lineage.schema_modeling_rag.source_tables IS 'SQL 涉及表名 JSON 数组，供 Jaccard 检索';
COMMENT ON COLUMN lineage.schema_modeling_rag.gmt_create IS '创建时间';
COMMENT ON COLUMN lineage.schema_modeling_rag.gmt_modified IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_schema_modeling_rag_table ON lineage.schema_modeling_rag (table_name);
CREATE INDEX IF NOT EXISTS idx_schema_modeling_rag_outcome ON lineage.schema_modeling_rag (outcome);

COMMIT;
