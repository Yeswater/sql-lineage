-- US931：血缘表节点 SQL 语句溯源字段
ALTER TABLE lineage.lineage_table_node
    ADD COLUMN IF NOT EXISTS statement_index   INT,
    ADD COLUMN IF NOT EXISTS source_sql_snippet TEXT,
    ADD COLUMN IF NOT EXISTS sql_offset_start   INT,
    ADD COLUMN IF NOT EXISTS sql_offset_end     INT;

COMMENT ON COLUMN lineage.lineage_table_node.statement_index IS '产生该节点的 SQL 语句序号（0-based，多语句脚本）';
COMMENT ON COLUMN lineage.lineage_table_node.source_sql_snippet IS '所属 SQL 语句全文或片段（持久化截断）';
COMMENT ON COLUMN lineage.lineage_table_node.sql_offset_start IS '节点关键字在 original_sql 中的起始字符偏移（闭区间）';
COMMENT ON COLUMN lineage.lineage_table_node.sql_offset_end IS '节点关键字在 original_sql 中的结束字符偏移（开区间）';
