package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CreateAsRule 单元测试
 * <p>
 * 覆盖：CREATE...AS SELECT 匹配判断、源表/目标表提取、字段映射
 */
@DisplayName("CreateAsRule CREATE...AS SELECT 规则测试")
class CreateAsRuleTest {

    private CreateAsRule rule;
    private AnalysisContext ctx;

    @BeforeEach
    void setUp() {
        rule = new CreateAsRule();
        ctx = AnalysisContext.builder().dialect("postgresql").build();
    }

    @Test
    @DisplayName("应匹配 CREATE 且有源表和目标表")
    void shouldMatchCreateAsSelect() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("CREATE")
                .sourceTables(List.of(ParsedASTNode.SourceTable.builder().tableName("t1").build()))
                .targetTables(List.of(ParsedASTNode.TargetTable.builder().tableName("t2").build()))
                .build();
        assertTrue(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配缺源表的 CREATE")
    void shouldNotMatchCreateWithoutSources() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("CREATE")
                .targetTables(List.of(ParsedASTNode.TargetTable.builder().tableName("t2").build()))
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("应提取源表和目标表")
    void shouldExtractTables() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("CREATE")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("src").build()))
                .targetTables(List.of(
                        ParsedASTNode.TargetTable.builder().tableName("tgt").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder().columnName("col").build()))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertEquals("src", result.getSourceTables().get(0).getTableName());
        assertEquals("SOURCE", result.getSourceTables().get(0).getType());
        assertEquals("tgt", result.getTargetTables().get(0).getTableName());
        assertEquals("TARGET", result.getTargetTables().get(0).getType());
    }

    @Test
    @DisplayName("应构建 CREATE...AS SELECT 字段映射")
    void shouldBuildCreateAsRelations() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("CREATE")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("src").build()))
                .targetTables(List.of(
                        ParsedASTNode.TargetTable.builder().tableName("tgt").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("a").sourceTableName("src").build(),
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("b").alias("new_b").sourceTableName("src").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertEquals(2, result.getRelations().size());

        LineageRelation rel1 = result.getRelations().get(0);
        assertEquals("src", rel1.getSourceTable());
        assertEquals("a", rel1.getSourceColumn());
        assertEquals("tgt", rel1.getTargetTable());
        assertEquals("a", rel1.getTargetColumn());

        LineageRelation rel2 = result.getRelations().get(1);
        assertEquals("b", rel2.getSourceColumn());
        assertEquals("new_b", rel2.getTargetColumn());
    }

    @Test
    @DisplayName("优先级应为 30")
    void shouldHavePriority30() {
        assertEquals(30, rule.getPriority());
    }
}
