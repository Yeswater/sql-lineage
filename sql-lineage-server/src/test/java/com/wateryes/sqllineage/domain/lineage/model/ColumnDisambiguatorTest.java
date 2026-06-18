package com.wateryes.sqllineage.domain.lineage.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ColumnDisambiguator 单元测试
 * <p>
 * 覆盖：单表消歧、多表唯一匹配、多表歧义无法消歧、无匹配、批量消歧
 */
@DisplayName("ColumnDisambiguator 同名列消歧器测试")
class ColumnDisambiguatorTest {

    private SchemaProvider schemaProvider;
    private ColumnDisambiguator disambiguator;

    @BeforeEach
    void setUp() {
        schemaProvider = new SchemaProvider() {
            @Override
            public List<ColumnInfo> getColumns(String tableName) {
                if ("orders".equals(tableName)) {
                    return List.of(
                            ColumnInfo.builder().columnName("id").build(),
                            ColumnInfo.builder().columnName("user_id").build(),
                            ColumnInfo.builder().columnName("amount").build()
                    );
                }
                if ("users".equals(tableName)) {
                    return List.of(
                            ColumnInfo.builder().columnName("id").build(),
                            ColumnInfo.builder().columnName("name").build(),
                            ColumnInfo.builder().columnName("email").build()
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
        disambiguator = new ColumnDisambiguator(schemaProvider);
    }

    @Test
    @DisplayName("单表中存在的列应能消歧")
    void shouldDisambiguateUniqueColumn() {
        // "amount" 只在 orders 表中存在
        String result = disambiguator.disambiguate("amount", List.of("orders", "users"));

        assertNotNull(result);
        assertEquals("orders.amount", result);
    }

    @Test
    @DisplayName("多表都存在的列应返回 null（无法消歧）")
    void shouldReturnNullForAmbiguousColumn() {
        // "id" 在 orders 和 users 中都存在
        String result = disambiguator.disambiguate("id", List.of("orders", "users"));

        assertNull(result, "同名列无法自动消歧应返回 null");
    }

    @Test
    @DisplayName("任何表都不存在的列应返回 null")
    void shouldReturnNullForNonExistentColumn() {
        String result = disambiguator.disambiguate("unknown_col", List.of("orders", "users"));

        assertNull(result);
    }

    @Test
    @DisplayName("null 列名应返回 null")
    void shouldReturnNullForNullColumn() {
        assertNull(disambiguator.disambiguate(null, List.of("orders")));
    }

    @Test
    @DisplayName("空表名列表应返回 null")
    void shouldReturnNullForEmptyTableNames() {
        assertNull(disambiguator.disambiguate("amount", List.of()));
    }

    @Test
    @DisplayName("批量消歧应正确处理多种情况")
    void shouldDisambiguateAll() {
        List<String> results = disambiguator.disambiguateAll(
                List.of("amount", "id", "unknown", "email"),
                List.of("orders", "users")
        );

        assertNotNull(results);
        assertEquals(4, results.size());

        assertEquals("orders.amount", results.get(0)); // 唯一匹配 orders
        assertNull(results.get(1), "id 在两张表中都存在"); // 歧义
        assertNull(results.get(2), "unknown_col 不存在"); // 不存在
        assertEquals("users.email", results.get(3)); // 唯一匹配 users
    }

    @Test
    @DisplayName("null 列名列表应返回空列表")
    void shouldReturnEmptyListForNullColumns() {
        List<String> results = disambiguator.disambiguateAll(null, List.of("orders"));
        assertTrue(results.isEmpty());
    }
}
