"""
SQLGlot Sidecar 血缘分分析核心逻辑 单元测试

覆盖场景：
- 方言列表获取
- 方言自动识别
- SELECT/INSERT/UPDATE/CREATE/MERGE 等多种 SQL 的血缘分析
- 边界情况：空 SQL、解析错误
"""

import json
import sys

import pytest

# 将被测试代码加入路径
sys.path.insert(0, "..")

from analyzer import (
    SUPPORTED_DIALECTS,
    _DIALECT_SIGNATURES,
    analyze_lineage,
    detect_dialect,
    normalize_dialect,
)


class TestSupportedDialects:
    """方言列表测试"""

    def test_dialect_count_at_least_30(self):
        """TC-1.1: 支持的方言数 >= 30"""
        assert len(SUPPORTED_DIALECTS) >= 30, f"方言数 {len(SUPPORTED_DIALECTS)} < 30"

    def test_dialect_contains_postgres_and_mysql(self):
        """TC-1.2: 包含 Postgres 和 MySQL 等关键方言（方言名大小写与 sqlglot 版本有关）"""
        present = {d.lower() for d in SUPPORTED_DIALECTS}
        assert "postgres" in present, f"缺少 postgres 方言，现有: {SUPPORTED_DIALECTS}"
        assert "mysql" in present, f"缺少 mysql 方言，现有: {SUPPORTED_DIALECTS}"

    def test_no_underscore_prefix_dialects(self):
        """TC-1.3: 不包含内部方言（下划线前缀）"""
        for d in SUPPORTED_DIALECTS:
            assert not d.startswith("_"), f"包含内部方言: {d}"

    def test_signature_table_has_at_least_30_entries(self):
        """TC-1.4: 特征签名表 >= 30 条（含各模式变体）"""
        assert len(_DIALECT_SIGNATURES) >= 30, f"特征签名数 {len(_DIALECT_SIGNATURES)} < 30"


class TestNormalizeDialect:
    """方言名称规范化测试"""

    def test_postgresql_to_postgres(self):
        assert normalize_dialect("postgresql") == "postgres"

    def test_sparksql_to_spark(self):
        assert normalize_dialect("sparksql") == "spark"

    def test_prestodb_to_presto(self):
        assert normalize_dialect("prestodb") == "presto"

    def test_trino_to_presto(self):
        assert normalize_dialect("trino") == "presto"

    def test_mssql_to_tsql(self):
        assert normalize_dialect("mssql") == "tsql"

    def test_unknown_dialect_preserved(self):
        assert normalize_dialect("clickhouse") == "clickhouse"


class TestDetectDialect:
    """方言自动识别测试"""

    def test_detect_postgres_by_ilike(self):
        """TC-2.1: ILIKE → postgres"""
        assert detect_dialect("SELECT * FROM t WHERE name ILIKE '%foo%'") == "postgres"

    def test_detect_postgres_by_array_agg(self):
        """TC-2.2: ARRAY_AGG → postgres"""
        assert detect_dialect("SELECT ARRAY_AGG(id) FROM t") == "postgres"

    def test_detect_mysql_by_date_format(self):
        """TC-2.3: DATE_FORMAT → mysql"""
        assert detect_dialect("SELECT DATE_FORMAT(now(), '%Y-%m-%d')") == "mysql"

    def test_detect_mysql_by_from_unixtime(self):
        """TC-2.4: FROM_UNIXTIME → mysql"""
        assert detect_dialect("SELECT FROM_UNIXTIME(created_at)") == "mysql"

    def test_detect_spark_by_cluster_by(self):
        """TC-2.5: CLUSTER BY → spark"""
        assert detect_dialect("SELECT * FROM t CLUSTER BY id") == "spark"

    def test_detect_spark_by_distribute_by(self):
        """TC-2.6: DISTRIBUTE BY → spark"""
        assert detect_dialect("SELECT * FROM t DISTRIBUTE BY id") == "spark"

    def test_detect_bigquery_by_unnest(self):
        """TC-2.7: UNNEST → bigquery"""
        assert detect_dialect("SELECT * FROM t CROSS JOIN UNNEST(arr) AS a") == "bigquery"

    def test_detect_hive_by_lateral_view(self):
        """TC-2.8: LATERAL VIEW → hive"""
        assert detect_dialect("SELECT * FROM t LATERAL VIEW EXPLODE(arr) v AS e") == "hive"

    def test_detect_hive_by_partitioned_by(self):
        """TC-2.9: PARTITIONED BY → hive"""
        assert detect_dialect("CREATE TABLE t (id INT) PARTITIONED BY (dt STRING)") == "hive"

    def test_detect_mssql_by_getdate(self):
        """TC-2.10: GETDATE → mssql（Python 特征表中标记为 mssql）"""
        assert detect_dialect("SELECT GETDATE()") == "mssql"

    def test_detect_mssql_by_top_n(self):
        """TC-2.11: TOP N → mssql"""
        assert detect_dialect("SELECT TOP 10 * FROM users ORDER BY id") == "mssql"

    def test_detect_oracle_by_nvl(self):
        """TC-2.12: NVL → oracle"""
        assert detect_dialect("SELECT NVL(name, 'N/A') FROM t") == "oracle"

    def test_detect_redshift_by_listagg(self):
        """TC-2.13: LISTAGG → redshift"""
        assert detect_dialect("SELECT LISTAGG(name, ',') FROM t") == "redshift"

    def test_detect_redshift_by_date_part(self):
        """TC-2.14: DATE_PART → redshift"""
        assert detect_dialect("SELECT DATE_PART(year, created_at) FROM t") == "redshift"

    def test_detect_presto_by_split_part(self):
        """TC-2.15: SPLIT_PART → presto"""
        assert detect_dialect("SELECT SPLIT_PART(name, '.', 1) FROM t") == "presto"

    def test_detect_default_postgres(self):
        """TC-2.16: 无特征匹配时默认 postgres"""
        assert detect_dialect("SELECT 1") == "postgres"

    def test_detect_empty_sql(self):
        """TC-2.17: 空字符串返回 postgres"""
        assert detect_dialect("") == "postgres"
        assert detect_dialect("   ") == "postgres"


class TestAnalyzeLineage:
    """血缘分析核心功能测试"""

    def test_analyze_simple_select(self):
        """TC-3.1: 简单 SELECT — 正确提取源表"""
        result = analyze_lineage("SELECT a, b FROM public.t1", "postgres")
        assert len(result.errors) == 0
        assert len(result.source_tables) == 1
        assert result.source_tables[0].qualified_name() == "public.t1"

    def test_analyze_select_with_join(self):
        """TC-3.2: SELECT + JOIN — 正确提取多个源表"""
        result = analyze_lineage(
            "SELECT t1.a, t2.b FROM public.t1 JOIN public.t2 ON t1.id = t2.id", "postgres"
        )
        assert len(result.errors) == 0
        table_names = [t.qualified_name() for t in result.source_tables]
        assert "public.t1" in table_names
        assert "public.t2" in table_names

    def test_analyze_insert_select(self):
        """TC-3.3: INSERT...SELECT — 正确提取源表和目标表"""
        result = analyze_lineage(
            "INSERT INTO dwd.fact_order SELECT * FROM ods.orders", "postgres"
        )
        assert len(result.errors) == 0
        target_names = [t.qualified_name() for t in result.target_tables]
        assert "dwd.fact_order" in target_names
        source_names = [t.qualified_name() for t in result.source_tables]
        assert "ods.orders" in source_names

    def test_analyze_select_with_cte(self):
        """TC-3.4: WITH CTE — 正确提取 CTE 中引用的源表"""
        result = analyze_lineage(
            "WITH cte AS (SELECT id FROM ods.users) SELECT * FROM cte JOIN dwd.orders ON cte.id = dwd.orders.user_id",
            "postgres",
        )
        assert len(result.errors) == 0
        table_names = [t.qualified_name() for t in result.source_tables]
        assert "ods.users" in table_names

    def test_analyze_create_as_select(self):
        """TC-3.5: CREATE...AS SELECT — 正确提取目标表和源表"""
        result = analyze_lineage(
            "CREATE TABLE dwd.fact_sales AS SELECT * FROM ods.sales", "postgres"
        )
        assert len(result.errors) == 0
        target_names = [t.qualified_name() for t in result.target_tables]
        assert "dwd.fact_sales" in target_names
        source_names = [t.qualified_name() for t in result.source_tables]
        assert "ods.sales" in source_names

    def test_analyze_update(self):
        """TC-3.6: UPDATE — 正确提取目标表"""
        result = analyze_lineage(
            "UPDATE dwd.fact_order SET status = 'done' WHERE id = 1", "postgres"
        )
        assert len(result.errors) == 0
        target_names = [t.qualified_name() for t in result.target_tables]
        assert "dwd.fact_order" in target_names

    def test_analyze_delete(self):
        """TC-3.7: DELETE — 正确提取源表"""
        result = analyze_lineage("DELETE FROM ods.tmp_data WHERE date < '2024-01-01'", "postgres")
        assert len(result.errors) == 0
        source_names = [t.qualified_name() for t in result.source_tables]
        assert "ods.tmp_data" in source_names

    def test_analyze_merge(self):
        """TC-3.8: MERGE — 正确提取源表和目标表"""
        result = analyze_lineage(
            "MERGE INTO dwd.target t USING ods.source s ON t.id = s.id "
            "WHEN MATCHED THEN UPDATE SET t.name = s.name",
            "postgres",
        )
        assert len(result.errors) == 0
        target_names = [t.qualified_name() for t in result.target_tables]
        assert "dwd.target" in target_names

    def test_analyze_mysql_dialect(self):
        """TC-3.9: MySQL 方言 SQL 分析"""
        result = analyze_lineage(
            "INSERT INTO dwd.fact_order SELECT * FROM ods.orders", "mysql"
        )
        assert len(result.errors) == 0
        target_names = [t.qualified_name() for t in result.target_tables]
        assert "dwd.fact_order" in target_names

    def test_analyze_spark_dialect(self):
        """TC-3.10: SparkSQL 方言 SQL 分析"""
        result = analyze_lineage(
            "INSERT INTO dwd.fact_sales PARTITION (dt) SELECT * FROM ods.sales", "spark"
        )
        assert len(result.errors) == 0

    def test_analyze_empty_sql(self):
        """TC-3.11: 空 SQL — 返回解析错误"""
        result = analyze_lineage("", "postgres")
        assert len(result.errors) > 0

    def test_analyze_invalid_sql(self):
        """TC-3.12: 无效 SQL — 返回解析错误"""
        result = analyze_lineage("THIS IS NOT SQL AT ALL", "postgres")
        assert len(result.errors) > 0

    def test_analyze_complex_bigquery(self):
        """TC-3.13: 复杂 BigQuery SQL 分析"""
        result = analyze_lineage(
            "SELECT ARRAY_AGG(DISTINCT name ORDER BY name) AS names FROM dataset.users",
            "bigquery",
        )
        assert len(result.source_tables) >= 1

    def test_result_to_dict_serializable(self):
        """TC-3.14: 分析结果可序列化为 JSON"""
        result = analyze_lineage("SELECT a FROM t1", "postgres")
        d = result.to_dict()
        assert isinstance(d, dict)
        assert "tables" in d
        assert "columns" in d
        assert "confidence" in d
        # 验证可 JSON 序列化
        json.dumps(d)


class TestTableRef:
    """表引用模型测试"""

    def test_qualified_name_with_catalog_and_db(self):
        from analyzer import TableRef

        t = TableRef(name="t1", catalog="mycat", db="mydb")
        assert t.qualified_name() == "mycat.mydb.t1"
        d = t.to_dict()
        assert d["tableName"] == "mycat.mydb.t1"

    def test_qualified_name_no_catalog(self):
        from analyzer import TableRef

        t = TableRef(name="t1", db="public")
        assert t.qualified_name() == "public.t1"

    def test_qualified_name_plain(self):
        from analyzer import TableRef

        t = TableRef(name="users")
        assert t.qualified_name() == "users"
