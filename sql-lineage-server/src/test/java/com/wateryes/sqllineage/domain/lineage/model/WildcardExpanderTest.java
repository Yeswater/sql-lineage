package com.wateryes.sqllineage.domain.lineage.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WildcardExpander 单元测试
 * <p>
 * 覆盖：SELECT * 展开、无 schema 返回空、多表列合并去重
 */
@DisplayName("WildcardExpander 通配符展开器测试")
class WildcardExpanderTest {

    private SchemaProvider schemaProvider;
    private WildcardExpander expander;

    @BeforeEach
    void setUp() {
        // 使用内联 SchemaProvider 实现
        schemaProvider = new SchemaProvider() {
            @Override
            public List<ColumnInfo> getColumns(String tableName) {
                if ("public.emp".equals(tableName)) {
                    return List.of(
                            ColumnInfo.builder().columnName("id").dataType("int").build(),
                            ColumnInfo.builder().columnName("name").dataType("varchar").build(),
                            ColumnInfo.builder().columnName("dept").dataType("varchar").build(),
                            ColumnInfo.builder().columnName("salary").dataType("decimal").build()
                    );
                }
                if ("public.dept".equals(tableName)) {
                    return List.of(
                            ColumnInfo.builder().columnName("id").dataType("int").build(),
                            ColumnInfo.builder().columnName("dept_name").dataType("varchar").build()
                    );
                }
                return List.of();
            }

            @Override
            public Map<String, List<ColumnInfo>> getSchemas(List<String> tableNames) {
                java.util.LinkedHashMap<String, List<ColumnInfo>> result = new java.util.LinkedHashMap<>();
                for (String tn : tableNames) {
                    List<ColumnInfo> cols = getColumns(tn);
                    if (!cols.isEmpty()) {
                        result.put(tn, cols);
                    }
                }
                return result;
            }
        };
        expander = new WildcardExpander(schemaProvider);
    }

    @Test
    @DisplayName("应将 SELECT * 展开为实际表列")
    void shouldExpandSelectStar() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("public.emp").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder().columnName("*").build()))
                .build();

        List<ColumnInfo> expanded = expander.expand(ast);

        assertNotNull(expanded);
        assertFalse(expanded.isEmpty());
        assertEquals(4, expanded.size());
        assertEquals("id", expanded.get(0).getColumnName());
        assertEquals("name", expanded.get(1).getColumnName());
        assertEquals("dept", expanded.get(2).getColumnName());
        assertEquals("salary", expanded.get(3).getColumnName());
    }

    @Test
    @DisplayName("多表 SELECT * 应合并列并去重")
    void shouldExpandMultipleTablesWithDedup() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("public.emp").build(),
                        ParsedASTNode.SourceTable.builder().tableName("public.dept").build()))
                .build();

        List<ColumnInfo> expanded = expander.expand(ast);

        assertNotNull(expanded);
        assertFalse(expanded.isEmpty());
        // emp 有 4 列 (id, name, dept, salary), dept 有 2 列 (id, dept_name)
        // 合并后: id 去重, 一共 5 列
        assertEquals(5, expanded.size(), "应合并两表列并去重同名列");
    }

    @Test
    @DisplayName("无源表时应返回空列表")
    void shouldReturnEmptyWhenNoSourceTables() {
        ParsedASTNode ast = ParsedASTNode.builder().build();

        List<ColumnInfo> expanded = expander.expand(ast);

        assertTrue(expanded.isEmpty());
    }

    @Test
    @DisplayName("无 schema 时应返回空列表")
    void shouldReturnEmptyWhenNoSchema() {
        SchemaProvider emptyProvider = new SchemaProvider() {
            @Override
            public List<ColumnInfo> getColumns(String tableName) {
                return List.of();
            }

            @Override
            public Map<String, List<ColumnInfo>> getSchemas(List<String> tableNames) {
                return Map.of();
            }
        };
        WildcardExpander emptyExpander = new WildcardExpander(emptyProvider);

        ParsedASTNode ast = ParsedASTNode.builder()
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("unknown_table").build()))
                .build();

        List<ColumnInfo> result = emptyExpander.expand(ast);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("展开后列的 ordering 应与源表顺序一致")
    void shouldPreserveTableOrder() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("public.dept").build(),
                        ParsedASTNode.SourceTable.builder().tableName("public.emp").build()))
                .build();

        List<ColumnInfo> expanded = expander.expand(ast);

        // dept 的列在前 (id, dept_name)，emp 的列在后 (id 已去重, name, dept, salary)
        assertNotNull(expanded);
        assertEquals("id", expanded.get(0).getColumnName()); // dept.id 先出现
        assertEquals("dept_name", expanded.get(1).getColumnName()); // dept.dept_name
        assertEquals("name", expanded.get(2).getColumnName()); // emp.name (id 已去重)
    }
}
