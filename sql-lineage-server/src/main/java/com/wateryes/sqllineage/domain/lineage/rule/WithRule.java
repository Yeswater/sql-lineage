package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * CTE（WITH）血缘规则 - 提取 CTE 内的表作为源表，CTE 名称作为目标表，构建 CTE 内部的血缘
 * <p>
 * 优先级：40（P0）
 */
@Component
public class WithRule implements LineageRule {

    @Override
    public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
        return ast.getCteNames() != null && !ast.getCteNames().isEmpty();
    }

    @Override
    public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
        LineageResult result = new LineageResult();

        // CTE 内部的源表就是当前 AST 的源表
        List<LineageTableNode> sourceNodes = buildSourceTableNodes(ast);
        result.setSourceTables(sourceNodes);

        // CTE 名称即为逻辑目标表
        List<LineageTableNode> targetNodes = buildCteTargetNodes(ast);
        result.setTargetTables(targetNodes);

        // 构建 CTE 内部的血缘关系
        List<LineageRelation> relations = buildCteRelations(ast);
        result.setRelations(relations);

        return result;
    }

    @Override
    public int getPriority() {
        return 40;
    }

    /**
     * 构建源表节点列表（CTE 内部的物理表引用）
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
     * 构建 CTE 目标表节点（CTE 名称作为逻辑表）
     */
    private List<LineageTableNode> buildCteTargetNodes(ParsedASTNode ast) {
        if (ast.getCteNames() == null || ast.getCteNames().isEmpty()) {
            return Collections.emptyList();
        }
        List<LineageTableNode> nodes = new ArrayList<>();
        for (String cteName : ast.getCteNames()) {
            nodes.add(LineageTableNode.builder()
                    .tableName(cteName)
                    .type("CTE")
                    .build());
        }
        return nodes;
    }

    /**
     * 构建 CTE 内部的字段级血缘关系
     */
    private List<LineageRelation> buildCteRelations(ParsedASTNode ast) {
        if (ast.getSelectColumns() == null || ast.getSelectColumns().isEmpty()
                || ast.getCteNames() == null || ast.getCteNames().isEmpty()) {
            return Collections.emptyList();
        }

        List<LineageRelation> relations = new ArrayList<>();
        String cteName = ast.getCteNames().get(0);

        for (ParsedASTNode.SelectColumn col : ast.getSelectColumns()) {
            String sourceTable = col.getSourceTableName();
            if (sourceTable == null && ast.getSourceTables() != null && !ast.getSourceTables().isEmpty()) {
                sourceTable = ast.getSourceTables().get(0).getTableName();
            }

            relations.add(LineageRelation.builder()
                    .sourceTable(sourceTable)
                    .sourceColumn(col.getColumnName())
                    .targetTable(cteName)
                    .targetColumn(col.getAlias() != null ? col.getAlias() : col.getColumnName())
                    .relationType("CTE")
                    .build());
        }
        return relations;
    }
}
