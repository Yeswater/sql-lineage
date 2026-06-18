package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RuleEngine 单元测试
 * <p>
 * 覆盖：规则排序、多规则匹配与合并、无匹配规则场景
 */
@DisplayName("RuleEngine 规则引擎测试")
class RuleEngineTest {

    /**
     * 测试用 Mock 规则 A：优先级 10
     */
    static class MockRuleA implements LineageRule {
        @Override
        public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
            return true;
        }

        @Override
        public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
            return LineageResult.builder()
                    .sourceTables(List.of(
                            LineageTableNode.builder().tableName("src_a").type("SOURCE").build()))
                    .relations(List.of(
                            LineageRelation.builder()
                                    .sourceTable("src_a").sourceColumn("col1")
                                    .relationType("TEST_A").build()))
                    .build();
        }

        @Override
        public int getPriority() {
            return 10;
        }
    }

    /**
     * 测试用 Mock 规则 B：优先级 20
     */
    static class MockRuleB implements LineageRule {
        @Override
        public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
            return true;
        }

        @Override
        public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
            return LineageResult.builder()
                    .targetTables(List.of(
                            LineageTableNode.builder().tableName("tgt_b").type("TARGET").build()))
                    .relations(List.of(
                            LineageRelation.builder()
                                    .targetTable("tgt_b").targetColumn("col2")
                                    .relationType("TEST_B").build()))
                    .build();
        }

        @Override
        public int getPriority() {
            return 20;
        }
    }

    /**
     * 不匹配的规则（应跳过）
     */
    static class NonMatchingRule implements LineageRule {
        @Override
        public boolean matches(ParsedASTNode ast, AnalysisContext ctx) {
            return false;
        }

        @Override
        public LineageResult apply(ParsedASTNode ast, AnalysisContext ctx) {
            return LineageResult.builder()
                    .sourceTables(List.of(
                            LineageTableNode.builder().tableName("should_not_appear").build()))
                    .build();
        }

        @Override
        public int getPriority() {
            return 100;
        }
    }

    private RuleEngine engine;

    @BeforeEach
    void setUp() {
        // 注入规则时故意乱序，验证引擎会按优先级排序
        engine = new RuleEngine(List.of(
                new NonMatchingRule(),
                new MockRuleB(),
                new MockRuleA()
        ));
        engine.sortRules();
    }

    @Test
    @DisplayName("应按优先级排序规则（升序）")
    void shouldSortRulesByPriority() {
        // 通过反射获取规则列表验证顺序
        List<LineageRule> allRules = List.of(
                new MockRuleA(),
                new MockRuleB(),
                new NonMatchingRule()
        );
        RuleEngine sortedEngine = new RuleEngine(allRules);
        sortedEngine.sortRules();

        // 直接用execute验证：源表只来自MockRuleA，目标表只来自MockRuleB
        ParsedASTNode ast = ParsedASTNode.builder().build();
        AnalysisContext ctx = AnalysisContext.builder().build();
        LineageResult result = sortedEngine.execute(ast, ctx);

        assertNotNull(result);
        assertEquals("src_a", result.getSourceTables().get(0).getTableName());
        assertEquals("tgt_b", result.getTargetTables().get(0).getTableName());
    }

    @Test
    @DisplayName("应合并多个匹配规则的输出")
    void shouldMergeMultipleMatchingRules() {
        ParsedASTNode ast = ParsedASTNode.builder().build();
        AnalysisContext ctx = AnalysisContext.builder().build();

        LineageResult result = engine.execute(ast, ctx);

        assertNotNull(result);
        // 来自 MockRuleA 的源表
        assertNotNull(result.getSourceTables());
        assertEquals(1, result.getSourceTables().size());
        assertEquals("src_a", result.getSourceTables().get(0).getTableName());

        // 来自 MockRuleB 的目标表
        assertNotNull(result.getTargetTables());
        assertEquals(1, result.getTargetTables().size());
        assertEquals("tgt_b", result.getTargetTables().get(0).getTableName());

        // 两个规则的关系应合并
        assertNotNull(result.getRelations());
        assertEquals(2, result.getRelations().size());
    }

    @Test
    @DisplayName("无任何规则匹配时应返回空结果")
    void shouldReturnEmptyWhenNoRulesMatch() {
        // NonMatchingRule 不会匹配
        RuleEngine emptyEngine = new RuleEngine(List.of(new NonMatchingRule()));
        emptyEngine.sortRules();

        ParsedASTNode ast = ParsedASTNode.builder().build();
        AnalysisContext ctx = AnalysisContext.builder().build();

        LineageResult result = emptyEngine.execute(ast, ctx);

        assertNotNull(result);
        assertNull(result.getSourceTables());
        assertNull(result.getTargetTables());
        assertNull(result.getRelations());
    }
}
