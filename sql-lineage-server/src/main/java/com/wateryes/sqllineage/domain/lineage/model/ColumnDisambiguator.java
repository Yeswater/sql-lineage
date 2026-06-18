package com.wateryes.sqllineage.domain.lineage.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 同名列消歧器 - 当多表有同名列时，根据 schema 确定列所属表
 * <p>
 * 常用于 WHERE、JOIN、子查询中不带表名前缀的裸列名的归属判定。
 */
public class ColumnDisambiguator {

    private final SchemaProvider schemaProvider;

    public ColumnDisambiguator(SchemaProvider schemaProvider) {
        this.schemaProvider = schemaProvider;
    }

    /**
     * 消歧 - 将不带表名前缀的列名匹配到正确的表
     *
     * @param columnName  不带表名的列名
     * @param tableNames  涉及的表名列表
     * @return 消歧后的完整列引用 "table.column"，若无法消歧返回 null
     */
    public String disambiguate(String columnName, List<String> tableNames) {
        if (columnName == null || columnName.isEmpty() || tableNames == null || tableNames.isEmpty()) {
            return null;
        }

        // 批量获取所有表的 schema
        Map<String, List<ColumnInfo>> schemas = schemaProvider.getSchemas(tableNames);

        String matchedTable = null;
        int matchCount = 0;

        for (String tableName : tableNames) {
            List<ColumnInfo> columns = schemas.get(tableName);
            if (columns != null) {
                boolean found = columns.stream()
                        .anyMatch(col -> columnName.equalsIgnoreCase(col.getColumnName()));
                if (found) {
                    matchedTable = tableName;
                    matchCount++;
                }
            }
        }

        // 只有恰好一表包含该列时才可自动消歧
        if (matchCount == 1) {
            return matchedTable + "." + columnName;
        }

        // matchCount == 0：无表包含该列
        // matchCount > 1：多表都包含该列，无法自动消歧
        return null;
    }

    /**
     * 批量消歧
     *
     * @param columnNames 不带表名的列名列表
     * @param tableNames  涉及的表名列表
     * @return 消歧后的完整列引用列表，无法消歧的项为 null
     */
    public List<String> disambiguateAll(List<String> columnNames, List<String> tableNames) {
        if (columnNames == null) {
            return List.of();
        }

        List<String> results = new ArrayList<>(columnNames.size());
        for (String col : columnNames) {
            results.add(disambiguate(col, tableNames));
        }
        return results;
    }
}
