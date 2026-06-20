-- 清理血缘分析测试脏数据（保留 datasource / table_metadata / system_config）
-- 用途：联调前重置分析历史、错误日志、流程跟踪、实时血缘

BEGIN;

DELETE FROM lineage.analysis_flow_node;
DELETE FROM lineage.ai_auto_fix_log;
DELETE FROM lineage.ai_suggestion_log;
DELETE FROM lineage.realtime_sql_log;
DELETE FROM lineage.lineage_analysis;
DELETE FROM lineage.analysis_error_log;
DELETE FROM lineage.analysis_task;
DELETE FROM lineage.sql_collection_task;

DELETE FROM lineage.column_lineage_cache WHERE analysis_id IS NOT NULL;

COMMIT;

-- 重置自增序列（可选，便于观察新 ID）
SELECT setval(pg_get_serial_sequence('lineage.analysis_task', 'id'), 1, false);
SELECT setval(pg_get_serial_sequence('lineage.lineage_analysis', 'id'), 1, false);
SELECT setval(pg_get_serial_sequence('lineage.analysis_error_log', 'id'), 1, false);
SELECT setval(pg_get_serial_sequence('lineage.analysis_flow_node', 'id'), 1, false);
