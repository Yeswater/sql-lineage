package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WithRule 单元测试
 * <p>
 * 覆盖：CTE 匹配判断、CTE 目标表构建、字段映射
 */
@DisplayName("WithRule CTE 血缘规则测试")
class WithRuleTest {

    private WithRule rule;
    private AnalysisContext ctx;

    @BeforeEach
    void setUp() {
        rule = new WithRule();
        ctx = AnalysisContext.builder().dialect("postgresql").build();
    }

    @Test
    @DisplayName("应匹配包含 CTE 的 AST")
    void shouldMatchWithCte() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .cteNames(List.of("my_cte"))
                .build();
        assertTrue(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配无 CTE 的 AST")
    void shouldNotMatchWithoutCte() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("应构建 CTE 节点（类型为 CTE）")
    void shouldBuildCteTargetNodes() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .cteNames(List.of("my_cte"))
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("physical_table").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder().columnName("a").build()))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getTargetTables());
        assertEquals(1, result.getTargetTables().size());
        assertEquals("my_cte", result.getTargetTables().get(0).getTableName());
        assertEquals("CTE", result.getTargetTables().get(0).getType());

        assertNotNull(result.getSourceTables());
        assertEquals("physical_table", result.getSourceTables().get(0).getTableName());
    }

    @Test
    @DisplayName("应构建 CTE 内部的字段级血缘关系")
    void shouldBuildCteRelations() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .cteNames(List.of("my_cte"))
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("src").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("id").sourceTableName("src").build(),
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("val").sourceTableName("src").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getRelations());
        assertEquals(2, result.getRelations().size());

        // src.id → my_cte.id
        LineageRelation rel1 = result.getRelations().get(0);
        assertEquals("src", rel1.getSourceTable());
        assertEquals("id", rel1.getSourceColumn());
        assertEquals("my_cte", rel1.getTargetTable());
        assertEquals("id", rel1.getTargetColumn());
        assertEquals("CTE", rel1.getRelationType());
    }

    @Test
    @DisplayName("优先级应为 40")
    void shouldHavePriority40() {
        assertEquals(40, rule.getPriority());
    }
}
