package com.wateryes.sqllineage.domain.lineage.rule;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * InsertSelectRule 单元测试
 * <p>
 * 覆盖：INSERT...SELECT 匹配判断、源表/目标表提取、字段映射
 */
@DisplayName("InsertSelectRule INSERT...SELECT 规则测试")
class InsertSelectRuleTest {

    private InsertSelectRule rule;
    private AnalysisContext ctx;

    @BeforeEach
    void setUp() {
        rule = new InsertSelectRule();
        ctx = AnalysisContext.builder().dialect("postgresql").build();
    }

    @Test
    @DisplayName("应匹配 INSERT 且包含 SELECT 列和源表")
    void shouldMatchInsertSelect() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("INSERT")
                .sourceTables(List.of(ParsedASTNode.SourceTable.builder().tableName("t1").build()))
                .selectColumns(List.of(ParsedASTNode.SelectColumn.builder().columnName("id").build()))
                .build();
        assertTrue(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配无 SELECT 列的 INSERT")
    void shouldNotMatchInsertWithoutColumns() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("INSERT")
                .sourceTables(List.of(ParsedASTNode.SourceTable.builder().tableName("t1").build()))
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("不应匹配 SELECT 语句")
    void shouldNotMatchSelect() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("SELECT")
                .build();
        assertFalse(rule.matches(ast, ctx));
    }

    @Test
    @DisplayName("应提取源表和目标表节点")
    void shouldExtractSourceAndTargetTables() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("INSERT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("src_table").build()
                ))
                .targetTables(List.of(
                        ParsedASTNode.TargetTable.builder().tableName("tgt_table").build()
                ))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder().columnName("col1").build(),
                        ParsedASTNode.SelectColumn.builder().columnName("col2").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getSourceTables());
        assertEquals(1, result.getSourceTables().size());
        assertEquals("src_table", result.getSourceTables().get(0).getTableName());
        assertEquals("SOURCE", result.getSourceTables().get(0).getType());

        assertNotNull(result.getTargetTables());
        assertEquals(1, result.getTargetTables().size());
        assertEquals("tgt_table", result.getTargetTables().get(0).getTableName());
        assertEquals("TARGET", result.getTargetTables().get(0).getType());
    }

    @Test
    @DisplayName("应构建 INSERT...SELECT 字段映射关系")
    void shouldBuildInsertSelectRelations() {
        ParsedASTNode ast = ParsedASTNode.builder()
                .statementType("INSERT")
                .sourceTables(List.of(
                        ParsedASTNode.SourceTable.builder().tableName("src").build()
                ))
                .targetTables(List.of(
                        ParsedASTNode.TargetTable.builder().tableName("tgt").build()
                ))
                .selectColumns(List.of(
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("id").alias("user_id").sourceTableName("src").build(),
                        ParsedASTNode.SelectColumn.builder()
                                .columnName("name").sourceTableName("src").build()
                ))
                .build();

        LineageResult result = rule.apply(ast, ctx);

        assertNotNull(result.getRelations());
        assertEquals(2, result.getRelations().size());

        // src.id → tgt.user_id
        LineageRelation rel1 = result.getRelations().get(0);
        assertEquals("src", rel1.getSourceTable());
        assertEquals("id", rel1.getSourceColumn());
        assertEquals("tgt", rel1.getTargetTable());
        assertEquals("user_id", rel1.getTargetColumn());
        assertEquals("INSERT_SELECT", rel1.getRelationType());

        // src.name → tgt.name
        LineageRelation rel2 = result.getRelations().get(1);
        assertEquals("name", rel2.getSourceColumn());
        assertEquals("name", rel2.getTargetColumn());
    }

    @Test
    @DisplayName("优先级应为 20")
    void shouldHavePriority20() {
        assertEquals(20, rule.getPriority());
    }
}
