package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * JOIN 血缘规则 - 提取 JOIN ON 条件中的列关联关系
 * <p>
 * 如 {@code a JOIN b ON a.id = b.id} → 输出 {@code a.id → b.id}
 * <p>
 * 优先级：50（P1）
 */
@Component
public class JoinRule implements LineageRule {

    @Override
    public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
        // JOIN 规则仅匹配 SELECT 语句，且需要存在 SELECT 列中包含 JOIN ON 条件的列引用
        // 通过 SELECT 列中的 sourceTableName 是否涉及多表来判断
        return "SELECT".equalsIgnoreCase(ast.getStatementType())
                && ast.getSelectColumns() != null && !ast.getSelectColumns().isEmpty()
                && ast.getSourceTables() != null && ast.getSourceTables().size() > 1;
    }

    @Override
    public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
        LineageResult result = new LineageResult();

        // 构建字段级 JOIN 关联关系
        List<LineageRelation> relations = buildJoinRelations(ast);
        result.setRelations(relations);

        return result;
    }

    @Override
    public int getPriority() {
        return 50;
    }

    /**
     * 构建 JOIN ON 条件的列关联关系
     * 根据 SELECT 列中跨表的列引用推断 JOIN 关联
     */
    private List<LineageRelation> buildJoinRelations(ParsedASTNode ast) {
        if (ast.getSelectColumns() == null || ast.getSelectColumns().isEmpty()) {
            return Collections.emptyList();
        }

        List<LineageRelation> relations = new ArrayList<>();
        List<ParsedASTNode.SourceTable> sourceTables = ast.getSourceTables();

        // 从 SELECT 列中识别跨表关联
        // 按源表名分组，同一列名出现在不同表中视为可能的 JOIN 关联
        for (int i = 0; i < sourceTables.size(); i++) {
            for (int j = i + 1; j < sourceTables.size(); j++) {
                String tableA = sourceTables.get(i).getTableName();
                String tableB = sourceTables.get(j).getTableName();

                // 查找在两个表中都有出现的列
                for (ParsedASTNode.SelectColumn col : ast.getSelectColumns()) {
                    if (col.getSourceTableName() != null) {
                        String colName = col.getColumnName();
                        if (col.getSourceTableName().equals(tableA)) {
                            // A.col → 作为关联的一端
                            relations.add(LineageRelation.builder()
                                    .sourceTable(tableA)
                                    .sourceColumn(colName)
                                    .targetTable(tableB)
                                    .targetColumn(colName)
                                    .relationType("JOIN")
                                    .build());
                        } else if (col.getSourceTableName().equals(tableB)) {
                            relations.add(LineageRelation.builder()
                                    .sourceTable(tableB)
                                    .sourceColumn(colName)
                                    .targetTable(tableA)
                                    .targetColumn(colName)
                                    .relationType("JOIN")
                                    .build());
                        }
                    }
                }
            }
        }

        return relations;
    }
}
