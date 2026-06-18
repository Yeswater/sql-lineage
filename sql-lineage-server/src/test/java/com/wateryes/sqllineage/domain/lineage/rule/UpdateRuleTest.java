package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UpdateRule 单元测试
 * <p>
 * 覆盖：UPDATE 匹配判断、源表/目标表提取、SET 子句列映射
 */
@DisplayName("UpdateRule UPDATE 血缘规则测试")
class UpdateRuleTest {

    private UpdateRule rule;
    private AnalysisContext ctx;

    @BeforeEach
    void setUp() {
        rule = new UpdateRule();
        ctx = AnalysisContext.builder().dialect("postgresql").build();
    }

    @Test
    @DisplayName("应匹配有目标表的 UPDATE")
    void shouldMatchUpdate() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("UPDATE")
                .targetTables(List.of(
                        ParsedASTNode.TargetTable.builder().tableName("t1").build()))
                .build();
        assertTrue(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配无目标表的语句")
    void shouldNotMatchWithoutTarget() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("UPDATE")
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配非 UPDATE 语句")
    void shouldNotMatchSelect() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("应提取 UPDATE 的源表和目标表")
    void shouldExtractSourceAndTarget() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("UPDATE")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("dim_table").build()))
                .targetTables(List.of(
                        ParsedASTNode.TargetTable.builder().tableName("fact_table").build()))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getSourceTables());
        assertEquals("dim_table", result.getSourceTables().get(0).getTableName());
        assertEquals("SOURCE", result.getSourceTables().get(0).getType());

        assertNotNull(result.getTargetTables());
        assertEquals("fact_table", result.getTargetTables().get(0).getTableName());
        assertEquals("TARGET", result.getTargetTables().get(0).getType());
    }

    @Test
    @DisplayName("应构建 SET 子句的字段映射")
    void shouldBuildUpdateRelations() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("UPDATE")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("src").build()))
                .targetTables(List.of(
                        ParsedASTNode.TargetTable.builder().tableName("tgt").build()))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("new_val").sourceTableName("src").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getRelations());
        assertFalse(result.getRelations().isEmpty());
        assertEquals("UPDATE", result.getRelations().get(0).getRelationType());
    }

    @Test
    @DisplayName("优先级应为 60")
    void shouldHavePriority60() {
        assertEquals(60, rule.getPriority());
    }
}
