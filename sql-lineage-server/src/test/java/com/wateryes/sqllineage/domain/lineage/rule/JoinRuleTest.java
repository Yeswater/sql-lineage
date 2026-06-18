package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JoinRule 单元测试
 * <p>
 * 覆盖：JOIN 匹配判断、跨表列关联关系构建
 */
@DisplayName("JoinRule JOIN 血缘规则测试")
class JoinRuleTest {

    private JoinRule rule;
    private AnalysisContext ctx;

    @BeforeEach
    void setUp() {
        rule = new JoinRule();
        ctx = AnalysisContext.builder().dialect("postgresql").build();
    }

    @Test
    @DisplayName("应匹配 SELECT+JOIN 多表且有列引用")
    void shouldMatchSelectWithJoin() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("t1").build(),
                        ParsedASTNode.SourceTable.builder().tableName("t2").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder().columnName("id").sourceTableName("t1").build()))
                .build();
        assertTrue(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配单表 SELECT")
    void shouldNotMatchSingleTable() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("t1").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder().columnName("id").build()))
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配非 SELECT 语句")
    void shouldNotMatchInsert() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("INSERT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("t1").build(),
                        ParsedASTNode.SourceTable.builder().tableName("t2").build()))
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("应构建跨表 JOIN 关联关系")
    void shouldBuildJoinRelations() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("orders").build(),
                        ParsedASTNode.SourceTable.builder().tableName("users").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("user_id").sourceTableName("orders").build(),
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("id").sourceTableName("users").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getRelations());
        assertFalse(result.getRelations().isEmpty());

        // 应产生 orders表列 与 users表列的关联
        boolean hasOrderUserIdRelation = result.getRelations().stream()
                .anyMatch(r -> "orders".equals(r.getSourceTable())
                        && "user_id".equals(r.getSourceColumn()));
        assertTrue(hasOrderUserIdRelation, "应包含 orders.user_id 的 JOIN 关联");

        // 关系类型为 JOIN
        assertEquals("JOIN", result.getRelations().get(0).getRelationType());
    }

    @Test
    @DisplayName("优先级应为 50")
    void shouldHavePriority50() {
        assertEquals(50, rule.getPriority());
    }
}
