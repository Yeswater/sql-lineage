-- SQL 血缘分析 数据库表结构
-- 数据库: PostgreSQL

CREATE TABLE IF NOT EXISTS lineage_analysis (
    id              BIGSERIAL       PRIMARY KEY,
    original_sql    TEXT            NOT NULL,
    summary         TEXT,
    raw_response    TEXT,
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS lineage_table_node (
    id              BIGSERIAL       PRIMARY KEY,
    analysis_id     BIGINT          NOT NULL REFERENCES lineage_analysis(id) ON DELETE CASCADE,
    table_name      VARCHAR(255)    NOT NULL,
    alias           VARCHAR(255),
    node_type       VARCHAR(50)     NOT NULL,
    columns         TEXT,
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_lineage_table_node_analysis_id ON lineage_table_node(analysis_id);

CREATE TABLE IF NOT EXISTS lineage_relation (
    id              BIGSERIAL       PRIMARY KEY,
    analysis_id     BIGINT          NOT NULL REFERENCES lineage_analysis(id) ON DELETE CASCADE,
    source_table    VARCHAR(255)    NOT NULL,
    source_column   VARCHAR(255),
    target_table    VARCHAR(255)    NOT NULL,
    target_column   VARCHAR(255),
    relation_type   VARCHAR(50),
    created_at      TIMESTAMP       DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_lineage_relation_analysis_id ON lineage_relation(analysis_id);
