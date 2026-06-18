package com.wateryes.sqllineage.domain.lineage.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通配符展开器 - 将 SELECT * 展开为实际列
 * <p>
 * 依赖 SchemaProvider 获取表元数据，将星号展开为具体的列名列表。
 * 按表顺序合并各表的列，并去重（同名列只保留第一次出现）。
 */
public class WildcardExpander {

    private final SchemaProvider schemaProvider;

    public WildcardExpander(SchemaProvider schemaProvider) {
        this.schemaProvider = schemaProvider;
    }

    /**
     * 将 SELECT * 展开为实际列名列表
     *
     * @param ast 已解析的 AST，包含源表名列表
     * @return 展开后的列信息列表，若找不到 schema 返回空列表（表示无法展开）
     */
    public List<ColumnInfo> expand(ParsedASTNode ast) {
        List<String> sourceTables = ast.getSourceTableNames();
        if (sourceTables.isEmpty()) {
            return List.of();
        }

        // 批量查询所有源表的 schema
        Map<String, List<ColumnInfo>> schemas = schemaProvider.getSchemas(sourceTables);
        if (schemas.isEmpty()) {
            return List.of();
        }

        // 按源表顺序合并各表的列，同名列只保留第一次出现
        List<ColumnInfo> result = new ArrayList<>();
        // 用 LinkedHashMap 保持顺序同时去重
        LinkedHashMap<String, ColumnInfo> seen = new LinkedHashMap<>();

        for (String tableName : sourceTables) {
            List<ColumnInfo> columns = schemas.get(tableName);
            if (columns != null) {
                for (ColumnInfo col : columns) {
                    seen.putIfAbsent(col.getColumnName(), col);
                }
            }
        }

        result.addAll(seen.values());
        return result;
    }
}
