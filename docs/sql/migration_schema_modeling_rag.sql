-- Schema 建模 RAG 表结构（与 sql-lineage-server/src/main/resources/sql/migration_schema_modeling_rag.sql 同步）
-- 执行：psql -U lineage -d sql_lineage -f migration_schema_modeling_rag.sql

CREATE TABLE IF NOT EXISTS lineage.schema_modeling_rag (
    id BIGSERIAL PRIMARY KEY,
    analysis_id BIGINT NOT NULL REFERENCES lineage.lineage_analysis(id),
    table_name VARCHAR(512) NOT NULL,
    sql_md5 VARCHAR(32),
    schema_json TEXT NOT NULL,
    outcome VARCHAR(16) NOT NULL,
    source_tables TEXT,
    gmt_create TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    gmt_modified TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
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
