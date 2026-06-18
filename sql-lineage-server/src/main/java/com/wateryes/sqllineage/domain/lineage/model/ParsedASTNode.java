package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 统一 AST 节点模型 - 屏蔽 JSqlParser / SQLGlot 等底层解析器差异
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ParsedASTNode {

    /** 源表列表（含别名） */
    private List<SourceTable> sourceTables;

    /** 目标表列表（INSERT/UPDATE/CREATE 的目标） */
    private List<TargetTable> targetTables;

    /** SELECT 列列表 */
    private List<SelectColumn> selectColumns;

    /** SQL 类型：SELECT / INSERT / UPDATE / DELETE / CREATE */
    private String statementType;

    /** 语句中包含的所有 CTE 名称 */
    private List<String> cteNames;

    /** 原始 SQL */
    private String originalSql;

    /**
     * 获取源表名列表（兼容已有代码）
     */
    public List<String> getSourceTableNames() {
        if (sourceTables == null || sourceTables.isEmpty()) {
            return List.of();
        }
        return sourceTables.stream()
                .map(SourceTable::getTableName)
                .toList();
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SourceTable {
        private String tableName;
        private String alias;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TargetTable {
        private String tableName;
        private String alias;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SelectColumn {
        /** 列名（可能是表达式） */
        private String columnName;

        /** AS 别名 */
        private String alias;

        /** 所属表名（可能为 null） */
        private String sourceTableName;
    }
}
