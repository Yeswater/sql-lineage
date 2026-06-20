package com.wateryes.sqllineage.infrastructure.lineage;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SqlGlotSidecarClient 单元测试
 * <p>
 * 覆盖：canHandle 判断逻辑、detectStatementType 语句类型推断（通过 public 方法间接覆盖）
 * </p>
 *
 * @author wateryes
 */
@DisplayName("SqlGlotSidecarClient 解析逻辑测试")
class SqlGlotSidecarClientTest {

    private final SqlGlotSidecarClient client = new SqlGlotSidecarClient(new ObjectMapper(), 30_000);

    // ==============================
    // canHandle 方法测试
    // ==============================

    @Test
    @DisplayName("TC-1.1: 非 PostgreSQL 方言应优先由 SQLGlot 处理")
    void shouldHandleNonPostgresDialect() {
        assertTrue(client.canHandle("SELECT 1", "mysql"), "MySQL 方言应由 SQLGlot 处理");
        assertTrue(client.canHandle("SELECT 1", "spark"), "SparkSQL 方言应由 SQLGlot 处理");
        assertTrue(client.canHandle("SELECT 1", "bigquery"), "BigQuery 方言应由 SQLGlot 处理");
    }

    @Test
    @DisplayName("TC-1.2: PostgreSQL 简单 SQL 应返回 false")
    void shouldNotHandleSimplePostgres() {
        assertFalse(client.canHandle("SELECT 1", "postgresql"), "PostgreSQL 简单 SELECT 应由 JSqlParser 处理");
    }

    @Test
    @DisplayName("TC-1.3: PostgreSQL 多语句应由 SQLGlot 处理")
    void shouldHandleMultiStatement() {
        assertTrue(client.canHandle("SELECT 1; SELECT 2", "postgresql"), "多语句应由 SQLGlot 处理");
    }

    @Test
    @DisplayName("TC-1.4: PostgreSQL CTE 应由 SQLGlot 处理")
    void shouldHandleCte() {
        assertTrue(client.canHandle("WITH cte AS (SELECT 1) SELECT * FROM cte", "postgresql"));
    }

    @Test
    @DisplayName("TC-1.5: PostgreSQL MERGE 应由 SQLGlot 处理")
    void shouldHandleMerge() {
        assertTrue(client.canHandle("MERGE INTO t USING s ON t.id = s.id WHEN MATCHED THEN UPDATE SET t.a = s.a", "postgresql"));
    }

    @Test
    @DisplayName("TC-1.6: PostgreSQL CREATE 应由 SQLGlot 处理")
    void shouldHandleCreate() {
        assertTrue(client.canHandle("CREATE TABLE t AS SELECT * FROM s", "postgresql"));
    }

    @Test
    @DisplayName("TC-1.7: 超长 SQL 应由 SQLGlot 处理")
    void shouldHandleLongSql() {
        String longSql = "SELECT " + "a".repeat(501) + " FROM t";
        assertTrue(client.canHandle(longSql, "postgresql"), "超长 SQL（>500 字符）应由 SQLGlot 处理");
    }

    @Test
    @DisplayName("TC-1.8: 短小 PostgreSQL SQL 应由 JSqlParser 处理")
    void shouldNotHandleShortPostgres() {
        assertFalse(client.canHandle("SELECT id, name FROM users WHERE age > 18", "postgresql"));
        assertFalse(client.canHandle("INSERT INTO t VALUES (1)", "postgres"));
    }

    @Test
    @DisplayName("TC-1.9: 空方言默认按 postgres 处理")
    void shouldHandleNullDialect() {
        assertFalse(client.canHandle("SELECT 1", null), "空方言简单 SQL 不应由 SQLGlot 处理");
    }
}
