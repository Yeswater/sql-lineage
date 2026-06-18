package com.wateryes.sqllineage.infrastructure.lineage;

import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JSqlParserAdapter 单元测试
 * <p>
 * 覆盖 10 类 SQL 解析：简单 SELECT、SELECT+JOIN、INSERT...SELECT、
 * CTE、子查询、CREATE...AS SELECT、UPDATE+JOIN、DELETE、聚合+GROUP BY、窗口函数
 */
@DisplayName("JSqlParserAdapter SQL 解析测试")
class JSqlParserAdapterTest {

    private final JSqlParserAdapter adapter = new JSqlParserAdapter();

    @Test
    @DisplayName("TC-1.1: 解析简单 SELECT 语句")
    void shouldParseSimpleSelect() {
        ParsedASTNode ast = adapter.parse("SELECT a, b FROM public.t1", "postgresql");

        assertNotNull(ast);
        assertEquals("SELECT", ast.getStatementType());
        assertNotNull(ast.getSourceTables());
        assertEquals(1, ast.getSourceTables().size());
        assertEquals("public.t1", ast.getSourceTables().get(0).getTableName());

        assertNotNull(ast.getSelectColumns());
        assertEquals(2, ast.getSelectColumns().size());
        assertEquals("a", ast.getSelectColumns().get(0).getColumnName());
        assertEquals("b", ast.getSelectColumns().get(1).getColumnName());
    }

    @Test
    @DisplayName("TC-1.2: 解析 SELECT + JOIN 语句")
    void shouldParseSelectWithJoin() {
        ParsedASTNode ast = adapter.parse(
                "SELECT t1.a, t2.b FROM public.t1 JOIN public.t2 ON t1.id = t2.id",
                "postgresql");

        assertNotNull(ast);
        assertEquals("SELECT", ast.getStatementType());
        // 源表应包含 t1 和 t2
        assertNotNull(ast.getSourceTables());

        List<String> tableNames = ast.getSourceTableNames();
        assertTrue(tableNames.contains("public.t1"),
                "源表应包含 public.t1，实际为: " + tableNames);
        assertTrue(tableNames.contains("public.t2"),
                "源表应包含 public.t2，实际为: " + tableNames);

        // SELECT 列应有
        assertNotNull(ast.getSelectColumns());
        assertTrue(ast.getSelectColumns().size() >= 2);
    }

    @Test
    @DisplayName("TC-1.3: 解析 INSERT...SELECT 语句")
    void shouldParseInsertSelect() {
        ParsedASTNode ast = adapter.parse(
                "INSERT INTO public.t2 SELECT * FROM public.t1",
                "postgresql");

        assertNotNull(ast);
        assertEquals("INSERT", ast.getStatementType());

        // 目标表
        assertNotNull(ast.getTargetTables());
        assertEquals(1, ast.getTargetTables().size());
        assertEquals("public.t2", ast.getTargetTables().get(0).getTableName());

        // 源表
        assertNotNull(ast.getSourceTables());
        assertEquals(1, ast.getSourceTables().size());
        assertEquals("public.t1", ast.getSourceTables().get(0).getTableName());
    }

    @Test
    @DisplayName("TC-1.4: 解析 CTE 语句")
    void shouldParseCte() {
        ParsedASTNode ast = adapter.parse(
                "WITH cte AS (SELECT id, name FROM public.t1) SELECT * FROM cte",
                "postgresql");

        assertNotNull(ast);
        assertEquals("SELECT", ast.getStatementType());

        // CTE 名称
        assertNotNull(ast.getCteNames());
        assertEquals(1, ast.getCteNames().size());
        assertEquals("cte", ast.getCteNames().get(0));

        // 主查询的源表包含 CTE 别名
        assertNotNull(ast.getSourceTables());
        assertTrue(ast.getSourceTableNames().contains("cte"));
    }

    @Test
    @DisplayName("TC-1.5: 解析子查询")
    void shouldParseSubquery() {
        ParsedASTNode ast = adapter.parse(
                "SELECT * FROM (SELECT id, name FROM public.t1) sub",
                "postgresql");

        assertNotNull(ast);
        assertEquals("SELECT", ast.getStatementType());

        // 源表应包含子查询中的 t1
        assertNotNull(ast.getSourceTables());
        assertTrue(ast.getSourceTableNames().contains("public.t1"));
    }

    @Test
    @DisplayName("TC-1.6: 解析 CREATE TABLE...AS SELECT 语句")
    void shouldParseCreateAsSelect() {
        ParsedASTNode ast = adapter.parse(
                "CREATE TABLE public.t2 AS SELECT * FROM public.t1",
                "postgresql");

        assertNotNull(ast);
        assertEquals("CREATE", ast.getStatementType());

        // 目标表
        assertNotNull(ast.getTargetTables());
        assertEquals(1, ast.getTargetTables().size());
        assertEquals("public.t2", ast.getTargetTables().get(0).getTableName());

        // 源表
        assertNotNull(ast.getSourceTables());
        assertEquals(1, ast.getSourceTables().size());
        assertEquals("public.t1", ast.getSourceTables().get(0).getTableName());
    }

    @Test
    @DisplayName("TC-1.7: 解析 UPDATE + JOIN 语句")
    void shouldParseUpdateWithJoin() {
        ParsedASTNode ast = adapter.parse(
                "UPDATE public.t1 SET col = t2.col FROM public.t2 WHERE t1.id = t2.id",
                "postgresql");

        assertNotNull(ast);
        assertEquals("UPDATE", ast.getStatementType());

        // 目标表
        assertNotNull(ast.getTargetTables());
        assertEquals(1, ast.getTargetTables().size());
        assertEquals("public.t1", ast.getTargetTables().get(0).getTableName());
    }

    @Test
    @DisplayName("TC-1.8: 解析 DELETE 语句")
    void shouldParseDelete() {
        ParsedASTNode ast = adapter.parse(
                "DELETE FROM public.t1 USING public.t2 WHERE t1.id = t2.id",
                "postgresql");

        assertNotNull(ast);
        assertEquals("DELETE", ast.getStatementType());

        // 目标表
        assertNotNull(ast.getTargetTables());
        assertEquals(1, ast.getTargetTables().size());
        assertEquals("public.t1", ast.getTargetTables().get(0).getTableName());
    }

    @Test
    @DisplayName("TC-1.9: 解析聚合 + GROUP BY 语句")
    void shouldParseAggregateWithGroupBy() {
        ParsedASTNode ast = adapter.parse(
                "SELECT dept, SUM(sal) FROM public.emp GROUP BY dept",
                "postgresql");

        assertNotNull(ast);
        assertEquals("SELECT", ast.getStatementType());

        // 源表
        assertNotNull(ast.getSourceTables());
        assertEquals(1, ast.getSourceTables().size());
        assertEquals("public.emp", ast.getSourceTables().get(0).getTableName());

        // SELECT 列（含聚合函数产生的列）
        assertNotNull(ast.getSelectColumns());
        assertTrue(ast.getSelectColumns().size() >= 2);
    }

    @Test
    @DisplayName("TC-1.10: 解析窗口函数语句")
    void shouldParseWindowFunction() {
        ParsedASTNode ast = adapter.parse(
                "SELECT *, ROW_NUMBER() OVER (PARTITION BY dept ORDER BY sal) AS rn FROM public.emp",
                "postgresql");

        assertNotNull(ast);
        assertEquals("SELECT", ast.getStatementType());

        // 源表
        assertNotNull(ast.getSourceTables());
        assertEquals(1, ast.getSourceTables().size());
        assertEquals("public.emp", ast.getSourceTables().get(0).getTableName());
    }

    @Test
    @DisplayName("canHandle 应返回 true（合法 SQL）")
    void shouldHandleValidSql() {
        assertTrue(adapter.canHandle("SELECT 1", "ansi"));
    }

    @Test
    @DisplayName("canHandle 应返回 false（非法 SQL）")
    void shouldRejectInvalidSql() {
        assertFalse(adapter.canHandle("INVALID SQL {{{", "ansi"));
    }

    @ParameterizedTest(name = "[{index}] SQL 类型: {0}")
    @MethodSource("sqlProvider")
    @DisplayName("参数化测试：多种 SQL 类型的解析结果")
    void shouldHandleVariousSqlTypes(String description, String sql, int expectedSources,
                                     int expectedTargets) {
        ParsedASTNode ast = adapter.parse(sql, "mysql");
        assertEquals(expectedSources,
                ast.getSourceTables() != null ? ast.getSourceTables().size() : 0,
                () -> "源表数不匹配: " + description);
        assertEquals(expectedTargets,
                ast.getTargetTables() != null ? ast.getTargetTables().size() : 0,
                () -> "目标表数不匹配: " + description);
    }

    static Stream<Arguments> sqlProvider() {
        return Stream.of(
                Arguments.of("简单 SELECT", "SELECT a, b FROM t1", 1, 0),
                Arguments.of("INSERT...SELECT", "INSERT INTO t2 SELECT * FROM t1", 1, 1),
                Arguments.of("CREATE AS SELECT", "CREATE TABLE t2 AS SELECT * FROM t1", 1, 1),
                Arguments.of("UPDATE", "UPDATE t1 SET col = 1", 0, 1),
                Arguments.of("DELETE", "DELETE FROM t1", 0, 1),
                Arguments.of("多表 JOIN", "SELECT a.*, b.c FROM t1 a JOIN t2 b ON a.id = b.id", 2, 0)
        );
    }
}
