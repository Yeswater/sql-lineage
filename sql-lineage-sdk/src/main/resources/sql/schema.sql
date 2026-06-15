-- SQL 血缘分析 数据库表结构
-- 数据库: PostgreSQL

-- 血缘分析记录表：存储每次 AI 分析的原始 SQL、摘要和原始响应
CREATE TABLE IF NOT EXISTS lineage_analysis (
    id              BIGSERIAL       PRIMARY KEY,                                -- 主键 ID
    original_sql    TEXT            NOT NULL,                                   -- 原始 SQL 语句
    summary         TEXT,                                                        -- 血缘分析摘要
    raw_response    TEXT,                                                        -- AI 原始响应 JSON
    sql_type        VARCHAR(20),                                                -- SQL 类型：DDL / DML / DQL
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP                   -- 创建时间
);

-- 血缘表节点表：存储分析结果中的源表和目标表信息
CREATE TABLE IF NOT EXISTS lineage_table_node (
    id              BIGSERIAL       PRIMARY KEY,                                -- 主键 ID
    analysis_id     BIGINT          NOT NULL REFERENCES lineage_analysis(id) ON DELETE CASCADE,  -- 所属分析记录 ID
    table_name      VARCHAR(255)    NOT NULL,                                   -- 表名
    alias           VARCHAR(255),                                                -- 别名（AS 子句）
    node_type       VARCHAR(50)     NOT NULL,                                   -- 节点类型：source / target
    columns         TEXT,                                                        -- 涉及的列名列表（逗号分隔）
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP                   -- 创建时间
);

CREATE INDEX idx_lineage_table_node_analysis_id ON lineage_table_node(analysis_id);

-- 血缘字段关系表：存储字段级别的数据流向关系
CREATE TABLE IF NOT EXISTS lineage_relation (
    id              BIGSERIAL       PRIMARY KEY,                                -- 主键 ID
    analysis_id     BIGINT          NOT NULL REFERENCES lineage_analysis(id) ON DELETE CASCADE,  -- 所属分析记录 ID
    source_table    VARCHAR(255)    NOT NULL,                                   -- 源表名
    source_column   VARCHAR(255),                                                -- 源列名
    target_table    VARCHAR(255)    NOT NULL,                                   -- 目标表名
    target_column   VARCHAR(255),                                                -- 目标列名
    relation_type   VARCHAR(50),                                                -- 关系类型：select / join / where / insert / update / delete / expression
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP                   -- 创建时间
);

CREATE INDEX idx_lineage_relation_analysis_id ON lineage_relation(analysis_id);

-- 基线元数据表：存储从数据库导入的存量表/视图定义，供 AI 血缘分析注入上下文
-- 与分析结果中的 lineage_table_node 物理分离，职责清晰
CREATE TABLE IF NOT EXISTS ingested_table (
    id              BIGSERIAL       PRIMARY KEY,                                -- 主键 ID
    table_name      VARCHAR(255)    NOT NULL,                                   -- 表名
    alias           VARCHAR(255),                                                -- 别名
    table_type      VARCHAR(50)     NOT NULL DEFAULT 'TABLE',                   -- 表类型：TABLE / VIEW / MATERIALIZED_VIEW
    columns         TEXT            NOT NULL,                                   -- 列定义 JSON：[{"name":"a","type":"int","comment":"编号"}]
    schema_name     VARCHAR(128),                                                -- 模式名（如 public、dbo）
    source          VARCHAR(255),                                                -- 来源描述：手动导入 / 数据库连接
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP,                  -- 创建时间
    updated_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP                   -- 更新时间
);

CREATE INDEX idx_ingested_table_name ON ingested_table(table_name);
CREATE INDEX idx_ingested_table_type ON ingested_table(table_type);
