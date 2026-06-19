package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * UPDATE 血缘规则 - 提取 SET 子句中的列依赖关系
 * <p>
 * 优先级：60（P1）
 */
@Component
public class UpdateRule implements LineageRule {

    @Override
    public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
        return "UPDATE".equalsIgnoreCase(ast.getStatementType())
                && ast.getTargetTables() != null && !ast.getTargetTables().isEmpty();
    }

    @Override
    public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
        LineageResult result = new LineageResult();

        // 构建源表节点（UPDATE 关联的 FROM 表）
        List<LineageTableNode> sourceNodes = buildSourceTableNodes(ast);
        result.setSourceTables(sourceNodes);

        // 构建目标表节点（被 UPDATE 的表）
        List<LineageTableNode> targetNodes = buildTargetTableNodes(ast);
        result.setTargetTables(targetNodes);

        // 构建 SET 子句中的字段级血缘关系
        List<LineageRelation> relations = buildUpdateRelations(ast);
        result.setRelations(relations);

        return result;
    }

    @Override
    public int getPriority() {
        return 60;
    }

    /**
     * 构建源表节点列表
     */
    private List<LineageTableNode> buildSourceTableNodes(ParsedASTNode ast) {
        if (ast.getSourceTables() == null || ast.getSourceTables().isEmpty()) {
            return Collections.emptyList();
        }
        List<LineageTableNode> nodes = new ArrayList<>();
        for (ParsedASTNode.SourceTable st : ast.getSourceTables()) {
            nodes.add(LineageTableNode.builder()
                    .tableName(st.getTableName())
                    .alias(st.getAlias())
                    .type("SOURCE")
                    .build());
        }
        return nodes;
    }

    /**
     * 构建目标表节点列表
     */
    private List<LineageTableNode> buildTargetTableNodes(ParsedASTNode ast) {
        if (ast.getTargetTables() == null || ast.getTargetTables().isEmpty()) {
            return Collections.emptyList();
        }
        List<LineageTableNode> nodes = new ArrayList<>();
        for (ParsedASTNode.TargetTable tt : ast.getTargetTables()) {
            nodes.add(LineageTableNode.builder()
                    .tableName(tt.getTableName())
                    .alias(tt.getAlias())
                    .type("TARGET")
                    .build());
        }
        return nodes;
    }

    /**
     * 构建 SET 子句中的字段级血缘关系
     * SET target_col = expr 中，将表达式引用的物理源列映射到目标列
     */
    private List<LineageRelation> buildUpdateRelations(ParsedASTNode ast) {
        if (ast.getSelectColumns() == null || ast.getSelectColumns().isEmpty()
                || ast.getTargetTables() == null || ast.getTargetTables().isEmpty()) {
            return Collections.emptyList();
        }

        String targetTableName = ast.getTargetTables().get(0).getTableName();
        List<ParsedASTNode.SourceTable> sourceTables = ast.getSourceTables() != null
                ? ast.getSourceTables() : Collections.emptyList();

        List<ParsedASTNode.SelectColumn> targetCols = new ArrayList<>();
        List<ParsedASTNode.SelectColumn> exprCols = new ArrayList<>();
        for (ParsedASTNode.SelectColumn col : ast.getSelectColumns()) {
            String srcTable = col.getSourceTableName();
            if (srcTable == null || isTargetTableRef(srcTable, targetTableName)) {
                targetCols.add(col);
            } else {
                exprCols.add(col);
            }
        }

        List<LineageRelation> relations = new ArrayList<>();
        int pairCount = Math.min(targetCols.size(), exprCols.size());
        for (int i = 0; i < pairCount; i++) {
            ParsedASTNode.SelectColumn tgtCol = targetCols.get(i);
            ParsedASTNode.SelectColumn srcCol = exprCols.get(i);
            String physicalSource = resolvePhysicalSourceTable(srcCol.getSourceTableName(), sourceTables);
            if (physicalSource == null) {
                continue;
            }
            relations.add(LineageRelation.builder()
                    .sourceTable(physicalSource)
                    .sourceColumn(srcCol.getColumnName())
                    .targetTable(targetTableName)
                    .targetColumn(tgtCol.getColumnName())
                    .relationType("UPDATE")
                    .build());
        }

        // 兼容仅含表达式列的简化 AST（单测等场景）
        if (relations.isEmpty() && !exprCols.isEmpty()) {
            for (ParsedASTNode.SelectColumn srcCol : exprCols) {
                String physicalSource = resolvePhysicalSourceTable(srcCol.getSourceTableName(), sourceTables);
                if (physicalSource == null) {
                    continue;
                }
                relations.add(LineageRelation.builder()
                        .sourceTable(physicalSource)
                        .sourceColumn(srcCol.getColumnName())
                        .targetTable(targetTableName)
                        .targetColumn(srcCol.getColumnName())
                        .relationType("UPDATE")
                        .build());
            }
        }
        return relations;
    }

    /**
     * 判断列引用是否指向 UPDATE 目标表本身
     */
    private boolean isTargetTableRef(String tableRef, String targetTableName) {
        if (tableRef == null || targetTableName == null) {
            return false;
        }
        return targetTableName.equals(tableRef)
                || targetTableName.endsWith("." + tableRef);
    }

    /**
     * 将列上的表引用解析为物理源表名（子查询别名归并到唯一物理源表）
     */
    private String resolvePhysicalSourceTable(String tableRef, List<ParsedASTNode.SourceTable> sourceTables) {
        if (tableRef == null || sourceTables.isEmpty()) {
            return null;
        }
        for (ParsedASTNode.SourceTable st : sourceTables) {
            if (tableRef.equals(st.getTableName())) {
                return st.getTableName();
            }
            if (st.getAlias() != null && tableRef.equals(st.getAlias())) {
                return st.getTableName();
            }
        }
        if (sourceTables.size() == 1) {
            return sourceTables.get(0).getTableName();
        }
        return null;
    }
}
