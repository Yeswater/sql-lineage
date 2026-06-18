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
     * SET target_col = expression 中 expression 引用的列 → target_col
     */
    private List<LineageRelation> buildUpdateRelations(ParsedASTNode ast) {
        if (ast.getSelectColumns() == null || ast.getSelectColumns().isEmpty()
                || ast.getTargetTables() == null || ast.getTargetTables().isEmpty()) {
            return Collections.emptyList();
        }

        List<LineageRelation> relations = new ArrayList<>();
        String targetTableName = ast.getTargetTables().get(0).getTableName();

        for (ParsedASTNode.SelectColumn col : ast.getSelectColumns()) {
            String sourceTable = col.getSourceTableName();
            String columnName = col.getColumnName();

            // 如果列有源表且源表与目标表不同，或 SET 表达式中引用了其他表的列
            if (sourceTable != null && !sourceTable.equals(targetTableName)
                    && ast.getSourceTables() != null
                    && ast.getSourceTables().stream().anyMatch(st -> st.getTableName().equals(sourceTable))) {
                relations.add(LineageRelation.builder()
                        .sourceTable(sourceTable)
                        .sourceColumn(columnName)
                        .targetTable(targetTableName)
                        .targetColumn(columnName)
                        .relationType("UPDATE")
                        .build());
            }
        }

        return relations;
    }
}
