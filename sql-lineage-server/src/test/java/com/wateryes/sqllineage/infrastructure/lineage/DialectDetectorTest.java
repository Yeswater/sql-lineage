package com.wateryes.sqllineage.infrastructure.lineage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DialectDetector 方言自动检测器单元测试
 * <p>
 * 覆盖 10+ 种方言的特征匹配、边界情况、preferSqlGlot 决策逻辑
 * </p>
 *
 * @author wateryes
 */
@DisplayName("DialectDetector 方言检测测试")
class DialectDetectorTest {

    private final DialectDetector detector = new DialectDetector();

    // ==============================
    // detect 方法 — 正常场景
    // ==============================

    @Test
    @DisplayName("TC-1.1: PostgreSQL — ARRAY_AGG")
    void detectPostgresByArrayAgg() {
        assertEquals("postgres", detector.detect("SELECT ARRAY_AGG(id) FROM t"));
    }

    @Test
    @DisplayName("TC-1.2: PostgreSQL — STRING_AGG")
    void detectPostgresByStringAgg() {
        assertEquals("postgres", detector.detect("SELECT STRING_AGG(name, ',') FROM t"));
    }

    @Test
    @DisplayName("TC-1.3: PostgreSQL — DATE_TRUNC")
    void detectPostgresByDateTrunc() {
        assertEquals("postgres", detector.detect("SELECT DATE_TRUNC('month', created_at) FROM t"));
    }

    @Test
    @DisplayName("TC-1.4: PostgreSQL — ILIKE")
    void detectPostgresByIlike() {
        assertEquals("postgres", detector.detect("SELECT * FROM t WHERE name ILIKE '%foo%'"));
    }

    @Test
    @DisplayName("TC-1.5: MySQL — DATE_FORMAT")
    void detectMysqlByDateFormat() {
        assertEquals("mysql", detector.detect("SELECT DATE_FORMAT(now(), '%Y-%m-%d')"));
    }

    @Test
    @DisplayName("TC-1.6: MySQL — FROM_UNIXTIME")
    void detectMysqlByFromUnixtime() {
        assertEquals("mysql", detector.detect("SELECT FROM_UNIXTIME(created_at)"));
    }

    @Test
    @DisplayName("TC-1.7: MySQL — 反引号引用")
    void detectMysqlByBacktick() {
        assertEquals("mysql", detector.detect("SELECT * FROM `users` WHERE `status` = 1"));
    }

    @Test
    @DisplayName("TC-1.8: SparkSQL — CLUSTER BY")
    void detectSparkByClusterBy() {
        assertEquals("spark", detector.detect("SELECT * FROM t CLUSTER BY id"));
    }

    @Test
    @DisplayName("TC-1.9: SparkSQL — DISTRIBUTE BY")
    void detectSparkByDistributeBy() {
        assertEquals("spark", detector.detect("SELECT * FROM t DISTRIBUTE BY id"));
    }

    @Test
    @DisplayName("TC-1.10: BigQuery — UNNEST")
    void detectBigQueryByUnnest() {
        assertEquals("bigquery", detector.detect("SELECT * FROM t CROSS JOIN UNNEST(arr) AS a"));
    }

    @Test
    @DisplayName("TC-1.11: Hive — LATERAL VIEW")
    void detectHiveByLateralView() {
        assertEquals("hive", detector.detect("SELECT * FROM t LATERAL VIEW EXPLODE(arr) v AS e"));
    }

    @Test
    @DisplayName("TC-1.12: Hive — PARTITIONED BY")
    void detectHiveByPartitionedBy() {
        assertEquals("hive", detector.detect("CREATE TABLE t (id INT) PARTITIONED BY (dt STRING)"));
    }

    @Test
    @DisplayName("TC-1.13: Hive — ROW FORMAT")
    void detectHiveByRowFormat() {
        assertEquals("hive", detector.detect("CREATE TABLE t ROW FORMAT DELIMITED FIELDS TERMINATED BY ','"));
    }

    @Test
    @DisplayName("TC-1.14: Presto — JSON_EXTRACT_SCALAR")
    void detectPrestoByJsonExtractScalar() {
        assertEquals("presto", detector.detect("SELECT JSON_EXTRACT_SCALAR(data, '$.name') FROM t"));
    }

    @Test
    @DisplayName("TC-1.15: Presto — SPLIT_PART")
    void detectPrestoBySplitPart() {
        assertEquals("presto", detector.detect("SELECT SPLIT_PART(name, '.', 1) FROM t"));
    }

    @Test
    @DisplayName("TC-1.16: Redshift — LISTAGG")
    void detectRedshiftByListagg() {
        assertEquals("redshift", detector.detect("SELECT LISTAGG(name, ',') FROM t"));
    }

    @Test
    @DisplayName("TC-1.17: Redshift — DATE_PART")
    void detectRedshiftByDatePart() {
        assertEquals("redshift", detector.detect("SELECT DATE_PART(year, created_at) FROM t"));
    }

    @Test
    @DisplayName("TC-1.18: SQL Server — GETDATE")
    void detectTsqlByGetdate() {
        assertEquals("tsql", detector.detect("SELECT GETDATE()"));
    }

    @Test
    @DisplayName("TC-1.19: SQL Server — TOP N")
    void detectTsqlByTop() {
        assertEquals("tsql", detector.detect("SELECT TOP 10 * FROM users ORDER BY id"));
    }

    @Test
    @DisplayName("TC-1.20: SQL Server — 方括号引用（配合 GETDATE 确保检测到 TSQL）")
    void detectTsqlBySquareBrackets() {
        assertEquals("tsql", detector.detect("SELECT GETDATE(), [name] FROM [dbo].[users]"));
    }

    // ==============================
    // detect 方法 — 边界情况
    // ==============================

    @Test
    @DisplayName("TC-2.1: 无特征匹配时默认 postgres")
    void detectDefaultPostgres() {
        assertEquals("postgres", detector.detect("SELECT 1"));
        assertEquals("postgres", detector.detect("SELECT a, b FROM t WHERE c = 1"));
    }

    @Test
    @DisplayName("TC-2.2: 空 SQL 返回 postgres")
    void detectEmptyReturnsPostgres() {
        assertEquals("postgres", detector.detect(""));
    }

    @Test
    @DisplayName("TC-2.3: null SQL 返回 postgres")
    void detectNullReturnsPostgres() {
        assertEquals("postgres", detector.detect(null));
    }

    @Test
    @DisplayName("TC-2.4: 空白 SQL 返回 postgres")
    void detectBlankReturnsPostgres() {
        assertEquals("postgres", detector.detect("   "));
    }

    // ==============================
    // preferSqlGlot 测试
    // ==============================

    @Test
    @DisplayName("TC-3.1: MySQL SQL → preferSqlGlot = true")
    void preferSqlGlotForMysql() {
        assertTrue(detector.preferSqlGlot("SELECT DATE_FORMAT(now(), '%Y-%m-%d')"));
    }

    @Test
    @DisplayName("TC-3.2: SparkSQL SQL → preferSqlGlot = true")
    void preferSqlGlotForSpark() {
        assertTrue(detector.preferSqlGlot("SELECT * FROM t CLUSTER BY id"));
    }

    @Test
    @DisplayName("TC-3.3: 简单 PostgreSQL → preferSqlGlot = false")
    void preferSqlGlotFalseForSimplePg() {
        assertFalse(detector.preferSqlGlot("SELECT 1"));
    }

    @ParameterizedTest
    @MethodSource("dialectDetectionProvider")
    @DisplayName("TC-4: 参数化检测 — 各方言 SQL 正确识别")
    void parameterizedDetect(String sql, String expectedDialect) {
        assertEquals(expectedDialect, detector.detect(sql));
    }

    static Stream<Arguments> dialectDetectionProvider() {
        return Stream.of(
                Arguments.of("SELECT ARRAY_AGG(id) FROM t", "postgres"),
                Arguments.of("SELECT DATE_FORMAT(now(), '%Y-%m-%d')", "mysql"),
                Arguments.of("SELECT * FROM t CLUSTER BY id", "spark"),
                Arguments.of("SELECT * FROM t CROSS JOIN UNNEST(arr) AS a", "bigquery"),
                Arguments.of("SELECT GETDATE()", "tsql"),
                Arguments.of("SELECT LISTAGG(name, ',') FROM t", "redshift")
        );
    }
}
