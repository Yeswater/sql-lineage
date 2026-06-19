package com.wateryes.sqllineage.infrastructure.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SQL 拆条器单元测试
 */
class SqlSplitterTest {

    private final SqlSplitter splitter = new SqlSplitter();

    @Test
    void shouldSplitMultipleStatements() {
        String sql = "SELECT * FROM table1;\nINSERT INTO table2 VALUES (1);\nUPDATE table3 SET col=1;";
        List<String> result = splitter.split(sql);
        assertEquals(3, result.size());
    }

    @Test
    void shouldHandleSingleStatement() {
        String sql = "SELECT col1, col2 FROM my_table WHERE id = 1";
        List<String> result = splitter.split(sql);
        assertEquals(1, result.size());
        assertTrue(result.get(0).startsWith("SELECT"));
    }

    @Test
    void shouldRemoveSingleLineComments() {
        String sql = "-- 这是注释\nSELECT * FROM t1;\n-- 另一行注释\nSELECT * FROM t2;";
        List<String> result = splitter.split(sql);
        assertEquals(2, result.size());
        assertTrue(result.get(0).startsWith("SELECT"));
        assertTrue(result.get(1).startsWith("SELECT"));
    }

    @Test
    void shouldRemoveBlockComments() {
        String sql = "/* 块注释 */\nSELECT * FROM t1;\n/* 多行\n 注释 */\nSELECT * FROM t2;";
        List<String> result = splitter.split(sql);
        assertEquals(2, result.size());
    }

    @Test
    void shouldHandleMixedDDLAndDML() {
        String sql = "DROP TABLE IF EXISTS tmp;\nCREATE TABLE tmp (id INT);\nINSERT INTO tmp VALUES (1);";
        List<String> result = splitter.split(sql);
        assertEquals(3, result.size());
        assertTrue(result.get(0).startsWith("DROP"));
        assertTrue(result.get(1).startsWith("CREATE"));
        assertTrue(result.get(2).startsWith("INSERT"));
    }

    @Test
    void shouldReturnEmptyOnBlankInput() {
        assertTrue(splitter.split((String) null).isEmpty());
        assertTrue(splitter.split("").isEmpty());
        assertTrue(splitter.split("   ").isEmpty());
    }

    @Test
    void shouldHandleCommentOnlyInput() {
        String sql = "-- 只有注释\n/* 块注释 */\n-- 又一行";
        List<String> result = splitter.split(sql);
        assertTrue(result.isEmpty());
    }

    @Test
    void shouldTrimWhitespace() {
        String sql = "  SELECT * FROM t1;  \n  SELECT * FROM t2;  ";
        List<String> result = splitter.split(sql);
        assertEquals(2, result.size());
        for (String stmt : result) {
            assertFalse(stmt.startsWith(" "));
            assertFalse(stmt.endsWith(" "));
        }
    }

    @Test
    void shouldHandleComplexSQL() {
        String sql = "WITH cte AS (SELECT * FROM t1) SELECT * FROM cte;";
        List<String> result = splitter.split(sql);
        assertEquals(1, result.size());
        assertTrue(result.get(0).contains("WITH"));
    }
}
