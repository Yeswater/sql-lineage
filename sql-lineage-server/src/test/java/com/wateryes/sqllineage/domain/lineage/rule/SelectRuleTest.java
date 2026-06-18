package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SelectRule 单元测试
 * <p>
 * 覆盖：匹配判断、源表提取、SELECT 列关系构建
 */
@DisplayName("SelectRule SELECT 血缘规则测试")
class SelectRuleTest {

    private SelectRule rule;
    private AnalysisContext ctx;

    @BeforeEach
    void setUp() {
        rule = new SelectRule();
        ctx = AnalysisContext.builder().dialect("postgresql").build();
    }

    @Test
    @DisplayName("SelectRule 应匹配 SELECT 语句")
    void shouldMatchSelectStatement() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .build();
        assertTrue(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("SelectRule 不应匹配非 SELECT 语句")
    void shouldNotMatchNonSelect() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("INSERT")
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("SelectRule 应提取源表为 LineageTableNode")
    void shouldExtractSourceTables() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("t1").build(),
                        ParsedASTNode.SourceTable.builder().tableName("t2").alias("t2_alias").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getSourceTables());
        assertEquals(2, result.getSourceTables().size());
        assertEquals("t1", result.getSourceTables().get(0).getTableName());
        assertEquals("t2", result.getSourceTables().get(1).getTableName());
        assertEquals("t2_alias", result.getSourceTables().get(1).getAlias());
    }

    @Test
    @DisplayName("SelectRule 应构建 SELECT 列的血缘关系")
    void shouldBuildSelectRelations() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("t1").build()
                ))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("id").sourceTableName("t1").build(),
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("name").alias("user_name").sourceTableName("t1").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getRelations());
        assertEquals(2, result.getRelations().size());

        // 验证第一条关系：t1.id → t1.id (SELECT)
        LineageRelation rel1 = result.getRelations().get(0);
        assertEquals("t1", rel1.getSourceTable());
        assertEquals("id", rel1.getSourceColumn());
        assertEquals("id", rel1.getTargetColumn());
        assertEquals("SELECT", rel1.getRelationType());

        // 验证第二条带别名的关系：t1.name → user_name
        LineageRelation rel2 = result.getRelations().get(1);
        assertEquals("t1", rel2.getSourceTable());
        assertEquals("name", rel2.getSourceColumn());
        assertEquals("user_name", rel2.getTargetColumn());
    }

    @Test
    @DisplayName("SelectRule 无 SELECT 列时不应产生血缘关系")
    void shouldReturnEmptyRelationsWhenNoColumns() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("t1").build()
                ))
                .selectColumns(List.of())
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertTrue(result.getRelations() == null || result.getRelations().isEmpty());
    }

    @Test
    @DisplayName("优先级应为 10")
    void shouldHavePriority10() {
        assertEquals(10, rule.getPriority());
    }
}
