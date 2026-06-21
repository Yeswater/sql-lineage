-- 阶段7：上下文记忆持久化表
CREATE TABLE IF NOT EXISTS lineage.lineage_context_memory (
    id BIGSERIAL PRIMARY KEY,
    memory_key VARCHAR(256) NOT NULL,
    memory_value TEXT NOT NULL,
    ttl_seconds BIGINT NOT NULL DEFAULT 3600,
    created_epoch_ms BIGINT NOT NULL,
    gmt_create TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    gmt_modified TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_context_memory_key UNIQUE (memory_key)
);

COMMENT ON TABLE lineage.lineage_context_memory IS 'OpenCode 格式上下文记忆持久化';
COMMENT ON COLUMN lineage.lineage_context_memory.id IS '主键 ID';
COMMENT ON COLUMN lineage.lineage_context_memory.memory_key IS '记忆键，如 table:users、sql:md5';
COMMENT ON COLUMN lineage.lineage_context_memory.memory_value IS '记忆内容文本';
COMMENT ON COLUMN lineage.lineage_context_memory.ttl_seconds IS 'TTL 秒数';
COMMENT ON COLUMN lineage.lineage_context_memory.created_epoch_ms IS '创建时间戳毫秒，用于过期判断';
COMMENT ON COLUMN lineage.lineage_context_memory.gmt_create IS '创建时间';
COMMENT ON COLUMN lineage.lineage_context_memory.gmt_modified IS '最后更新时间';

CREATE INDEX IF NOT EXISTS idx_context_memory_key ON lineage.lineage_context_memory (memory_key);
