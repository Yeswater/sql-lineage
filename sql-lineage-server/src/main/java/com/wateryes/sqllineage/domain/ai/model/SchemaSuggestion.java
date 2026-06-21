package com.wateryes.sqllineage.domain.ai.model;

import java.util.List;

/**
 * AI 建议的 Schema 模型——描述 AI 对某个未知表的列结构推断
 *
 * @author wateryes
 */
public class SchemaSuggestion {

    /** 表名 */
    private String tableName;

    /** AI 推断的表用途说明 */
    private String inferredPurpose;

    /** AI 建议的列列表 */
    private List<SuggestedColumn> columns;

    public SchemaSuggestion() {}

    public SchemaSuggestion(String tableName, String inferredPurpose, List<SuggestedColumn> columns) {
        this.tableName = tableName;
        this.inferredPurpose = inferredPurpose;
        this.columns = columns;
    }

    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }
    public String getInferredPurpose() { return inferredPurpose; }
    public void setInferredPurpose(String inferredPurpose) { this.inferredPurpose = inferredPurpose; }
    public List<SuggestedColumn> getColumns() { return columns; }
    public void setColumns(List<SuggestedColumn> columns) { this.columns = columns; }

    /**
     * AI 建议的列
     */
    public static class SuggestedColumn {
        /** 列名 */
        private String columnName;
        /** AI 推断的类型（如 BIGINT, VARCHAR(100)） */
        private String inferredType;
        /** 是否主键 */
        private boolean primaryKey;
        /** 外键引用（如 "departments.id"），无则为 null */
        private String foreignKeyRef;

        /** 校验状态：OK / WARN / CONFLICT */
        private String validationStatus;

        public SuggestedColumn() {}

        public SuggestedColumn(String columnName, String inferredType, boolean primaryKey, String foreignKeyRef) {
            this.columnName = columnName;
            this.inferredType = inferredType;
            this.primaryKey = primaryKey;
            this.foreignKeyRef = foreignKeyRef;
        }

        public String getColumnName() { return columnName; }
        public void setColumnName(String columnName) { this.columnName = columnName; }
        public String getInferredType() { return inferredType; }
        public void setInferredType(String inferredType) { this.inferredType = inferredType; }
        public boolean isPrimaryKey() { return primaryKey; }
        public void setPrimaryKey(boolean primaryKey) { this.primaryKey = primaryKey; }
        public String getForeignKeyRef() { return foreignKeyRef; }
        public void setForeignKeyRef(String foreignKeyRef) { this.foreignKeyRef = foreignKeyRef; }
        public String getValidationStatus() { return validationStatus; }
        public void setValidationStatus(String validationStatus) { this.validationStatus = validationStatus; }
    }
}
