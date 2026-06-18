package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * CREATE TABLE ... AS SELECT 血缘规则 - 提取 SELECT 源表与目标表的血缘关系
 * <p>
 * 优先级：30（P0）
 */
@Component
public class CreateAsRule implements LineageRule {

    @Override
    public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
        return "CREATE".equalsIgnoreCase(ast.getStatementType())
                && ast.getTargetTables() != null && !ast.getTargetTables().isEmpty()
                && ast.getSourceTables() != null && !ast.getSourceTables().isEmpty();
    }

    @Override
    public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
        LineageResult result = new LineageResult();

        // 构建源表节点
        List<LineageTableNode> sourceNodes = buildSourceTableNodes(ast);
        result.setSourceTables(sourceNodes);

        // 构建目标表节点
        List<LineageTableNode> targetNodes = buildTargetTableNodes(ast);
        result.setTargetTables(targetNodes);

        // 构建字段级血缘关系
        List<LineageRelation> relations = buildCreateAsRelations(ast);
        result.setRelations(relations);

        return result;
    }

    @Override
    public int getPriority() {
        return 30;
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
     * 构建 CREATE TABLE ... AS SELECT 的字段级血缘关系
     */
    private List<LineageRelation> buildCreateAsRelations(ParsedASTNode ast) {
        if (ast.getSelectColumns() == null || ast.getSelectColumns().isEmpty()
                || ast.getTargetTables() == null || ast.getTargetTables().isEmpty()) {
            return Collections.emptyList();
        }

        List<LineageRelation> relations = new ArrayList<>();
        String targetTableName = ast.getTargetTables().get(0).getTableName();

        for (ParsedASTNode.SelectColumn col : ast.getSelectColumns()) {
            String sourceTable = col.getSourceTableName();
            if (sourceTable == null && ast.getSourceTables() != null && !ast.getSourceTables().isEmpty()) {
                sourceTable = ast.getSourceTables().get(0).getTableName();
            }

            relations.add(LineageRelation.builder()
                    .sourceTable(sourceTable)
                    .sourceColumn(col.getColumnName())
                    .targetTable(targetTableName)
                    .targetColumn(col.getAlias() != null ? col.getAlias() : col.getColumnName())
                    .relationType("CREATE_AS_SELECT")
                    .build());
        }
        return relations;
    }
}
