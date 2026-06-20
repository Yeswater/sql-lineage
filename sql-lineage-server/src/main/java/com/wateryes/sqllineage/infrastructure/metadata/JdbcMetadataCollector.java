package com.wateryes.sqllineage.infrastructure.metadata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

/**
 * JDBC 元数据采集器——通过 JDBC 获取数据库表的列信息和 DDL
 * <p>
 * 使用 {@link DatabaseMetaData#getTables()} 和 {@link DatabaseMetaData#getColumns()}
 * 采集表结构，生成可用于 {@code table_metadata} 表的 JSON 格式元数据。
 *
 * @author wateryes
 */
@Component
public class JdbcMetadataCollector {

    private static final Logger log = LoggerFactory.getLogger(JdbcMetadataCollector.class);

    /** 默认排除的系统 Schema */
    private static final Set<String> SYSTEM_SCHEMAS = Set.of(
            "information_schema", "pg_catalog", "pg_toast",
            "mysql", "performance_schema", "sys");

    /** 默认排除的系统表类型 */
    private static final Set<String> SYSTEM_TABLE_TYPES = Set.of("SYSTEM TABLE", "SYSTEM VIEW");

    /** 需要采集的表类型 */
    private static final List<String> TABLE_TYPES = List.of("TABLE", "VIEW", "MATERIALIZED VIEW");

    /**
     * 采集指定数据源的表元数据
     *
     * @param dataSource    数据源
     * @param schemaPattern schema 匹配模式（null 或 "%" 表示所有）
     * @return 表元数据集合，key 为 "schema.table" 格式的完整表名
     */
    public Map<String, TableMeta> collectTableMetadata(DataSource dataSource, String schemaPattern) {
        Map<String, TableMeta> result = new LinkedHashMap<>();

        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData metaData = conn.getMetaData();
            String catalog = conn.getCatalog();

            // 1. 获取所有表
            try (ResultSet tables = metaData.getTables(catalog, schemaPattern, "%", TABLE_TYPES.toArray(new String[0]))) {
                while (tables.next()) {
                    String schema = tables.getString("TABLE_SCHEM");
                    String tableName = tables.getString("TABLE_NAME");
                    String tableType = tables.getString("TABLE_TYPE");
                    String remarks = tables.getString("REMARKS");

                    // MySQL 等库 TABLE_SCHEM 常为空，用 catalog（库名）作为逻辑 schema
                    if (schema == null || schema.isBlank()) {
                        schema = catalog != null && !catalog.isBlank() ? catalog : "default";
                    }
                    // 跳过系统 Schema
                    if (SYSTEM_SCHEMAS.contains(schema.toLowerCase())) {
                        continue;
                    }
                    // 跳过系统表类型
                    if (tableType != null && SYSTEM_TABLE_TYPES.contains(tableType.toUpperCase())) {
                        continue;
                    }

                    String fullName = schema + "." + tableName;
                    TableMeta meta = new TableMeta(schema, tableName, tableType, remarks);

                    // 2. 获取列信息
                    try (ResultSet columns = metaData.getColumns(catalog, schema, tableName, "%")) {
                        while (columns.next()) {
                            String colName = columns.getString("COLUMN_NAME");
                            String colType = columns.getString("TYPE_NAME");
                            int colSize = columns.getInt("COLUMN_SIZE");
                            int nullable = columns.getInt("NULLABLE");
                            String colDef = columns.getString("COLUMN_DEF");
                            String colRemarks = columns.getString("REMARKS");

                            ColumnMeta colMeta = new ColumnMeta(colName, colType, colSize,
                                    nullable == DatabaseMetaData.columnNullable, colDef, colRemarks);
                            meta.addColumn(colMeta);
                        }
                    }

                    // 3. 获取主键信息
                    try (ResultSet pk = metaData.getPrimaryKeys(catalog, schema, tableName)) {
                        List<String> pkColumns = new ArrayList<>();
                        while (pk.next()) {
                            pkColumns.add(pk.getString("COLUMN_NAME"));
                        }
                        meta.setPrimaryKeys(pkColumns);
                    }

                    result.put(fullName, meta);
                }
            }

            log.info("JDBC 元数据采集完成: {} 个表/视图", result.size());

        } catch (SQLException e) {
            log.error("JDBC 元数据采集失败: {}", e.getMessage(), e);
            throw new RuntimeException("数据库元数据采集失败: " + e.getMessage(), e);
        }

        return result;
    }

    /**
     * 生成用于存储的 columns_json
     */
    public String toColumnsJson(List<ColumnMeta> columns) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (ColumnMeta col : columns) {
            if (!first) {
                sb.append(",");
            }
            sb.append("{");
            sb.append("\"name\":\"").append(escapeJson(col.name)).append("\"");
            sb.append(",\"type\":\"").append(escapeJson(col.type)).append("\"");
            sb.append(",\"size\":").append(col.size);
            sb.append(",\"nullable\":").append(col.nullable);
            if (col.defaultValue != null) {
                sb.append(",\"defaultValue\":\"").append(escapeJson(col.defaultValue)).append("\"");
            }
            if (col.comment != null && !col.comment.isBlank()) {
                sb.append(",\"comment\":\"").append(escapeJson(col.comment)).append("\"");
            }
            sb.append("}");
            first = false;
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * 生成 DDL 语句片段
     */
    public String generateDdlSnippet(String tableName, List<ColumnMeta> columns) {
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE TABLE ").append(tableName).append(" (\n");
        for (int i = 0; i < columns.size(); i++) {
            ColumnMeta col = columns.get(i);
            sb.append("  ").append(col.name).append(" ").append(col.type);
            if (col.size > 0) {
                sb.append("(").append(col.size).append(")");
            }
            if (!col.nullable) {
                sb.append(" NOT NULL");
            }
            if (col.defaultValue != null) {
                sb.append(" DEFAULT ").append(col.defaultValue);
            }
            if (i < columns.size() - 1) {
                sb.append(",");
            }
            sb.append("\n");
        }
        sb.append(")");
        return sb.toString();
    }

    /**
     * JSON 字符串转义
     */
    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    /**
     * 表元数据
     */
    public static class TableMeta {

        private final String schema;
        private final String tableName;
        private final String tableType;
        private final String comment;
        private final List<ColumnMeta> columns = new ArrayList<>();
        private List<String> primaryKeys = List.of();

        public TableMeta(String schema, String tableName, String tableType, String comment) {
            this.schema = schema;
            this.tableName = tableName;
            this.tableType = tableType;
            this.comment = comment;
        }

        public void addColumn(ColumnMeta column) {
            this.columns.add(column);
        }

        public void setPrimaryKeys(List<String> primaryKeys) {
            this.primaryKeys = primaryKeys;
        }

        public String getSchema() { return schema; }
        public String getTableName() { return tableName; }
        public String getFullName() { return schema + "." + tableName; }
        public String getTableType() { return tableType; }
        public String getComment() { return comment; }
        public List<ColumnMeta> getColumns() { return Collections.unmodifiableList(columns); }
        public List<String> getPrimaryKeys() { return Collections.unmodifiableList(primaryKeys); }
    }

    /**
     * 列元数据
     */
    public static class ColumnMeta {

        private final String name;
        private final String type;
        private final int size;
        private final boolean nullable;
        private final String defaultValue;
        private final String comment;

        public ColumnMeta(String name, String type, int size,
                          boolean nullable, String defaultValue, String comment) {
            this.name = name;
            this.type = type;
            this.size = size;
            this.nullable = nullable;
            this.defaultValue = defaultValue;
            this.comment = comment;
        }

        public String getName() { return name; }
        public String getType() { return type; }
        public int getSize() { return size; }
        public boolean isNullable() { return nullable; }
        public String getDefaultValue() { return defaultValue; }
        public String getComment() { return comment; }
    }
}
