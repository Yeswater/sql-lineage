package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SELECT 血缘规则 - 提取 SELECT 列表中的列到 FROM/JOIN 表的列映射
 * <p>
 * 优先级：10（P0）
 */
@Component
public class SelectRule implements LineageRule {

    @Override
    public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
        return "SELECT".equalsIgnoreCase(ast.getStatementType());
    }

    @Override
    public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
        LineageResult result = new LineageResult();

        // 构建源表节点
        List<LineageTableNode> sourceNodes = buildSourceTableNodes(ast);
        result.setSourceTables(sourceNodes);

        // 构建 SELECT 列的字段级血缘关系
        List<LineageRelation> relations = buildSelectRelations(ast);
        result.setRelations(relations);

        return result;
    }

    @Override
    public int getPriority() {
        return 10;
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
     * 构建 SELECT 列的字段级血缘关系
     * SELECT 列视为自引用关系，为后续展开提供基础
     */
    private List<LineageRelation> buildSelectRelations(ParsedASTNode ast) {
        if (ast.getSelectColumns() == null || ast.getSelectColumns().isEmpty()) {
            return Collections.emptyList();
        }
        List<LineageRelation> relations = new ArrayList<>();
        for (ParsedASTNode.SelectColumn col : ast.getSelectColumns()) {
            String sourceTable = col.getSourceTableName();
            if (sourceTable == null && ast.getSourceTables() != null && !ast.getSourceTables().isEmpty()) {
                // 如果未指定源表，取第一个源表
                sourceTable = ast.getSourceTables().get(0).getTableName();
            }
            // 纯 SELECT 无物理目标表，按自引用写入（满足 lineage_relation.target_table NOT NULL）
            if (sourceTable == null || sourceTable.isBlank()) {
                continue;
            }
            String targetTable = sourceTable;

            relations.add(LineageRelation.builder()
                    .sourceTable(sourceTable)
                    .sourceColumn(col.getColumnName())
                    .targetTable(targetTable)
                    .targetColumn(col.getAlias() != null ? col.getAlias() : col.getColumnName())
                    .relationType("SELECT")
                    .build());
        }
        return relations;
    }
}
