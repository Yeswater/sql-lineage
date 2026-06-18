package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LineageFusionEngine 单元测试 - 覆盖 6 种融合场景
 * <p>
 * 场景：
 * 1. 仅 Parser + 有 Schema → PARSER_HIGH
 * 2. 仅 Parser + 无 Schema → PARSER_MEDIUM
 * 3. Parser + AI 一致 → HYBRID
 * 4. Parser + AI 冲突 → CONFLICT
 * 5. 仅 AI → AI_MEDIUM
 * 6. 无结果 → AI_LOW
 */
@DisplayName("LineageFusionEngine 融合引擎测试")
class LineageFusionEngineTest {

    private LineageFusionEngine engine;

    @BeforeEach
    void setUp() {
        TableLineageFuser tableFuser = new TableLineageFuser();
        ColumnLineageFuser columnFuser = new ColumnLineageFuser();
        ConflictDetector conflictDetector = new ConflictDetector();
        engine = new LineageFusionEngine(tableFuser, columnFuser, conflictDetector);
    }

    private SqlLineageResult createSource(String table, String col, String targetCol) {
        return SqlLineageResult.builder()
                .sourceTables(List.of(
                        LineageTableNode.builder().tableName(table).type("SOURCE").build()))
                .relations(List.of(
                        LineageRelation.builder()
                                .sourceTable(table)
                                .sourceColumn(col)
                                .targetColumn(targetCol)
                                .build()))
                .build();
    }

    @Test
    @DisplayName("场景1: 仅 Parser 且有 Schema → PARSER_HIGH")
    void onlyParserWithSchemaShouldReturnParserHigh() {
        SqlLineageResult parserResult = createSource("t1", "id", "id");

        FusionResult result = engine.fuse(parserResult, null, true);

        assertEquals(ConfidenceLevel.PARSER_HIGH, result.getConfidence());
        assertEquals("parser", result.getParseSource());
        // 仅 Parser 时有自身的关系，冲突检测会标记"仅传统解析器识别"，这属于正常提示
    }

    @Test
    @DisplayName("场景2: 仅 Parser 且无 Schema → PARSER_MEDIUM")
    void onlyParserWithoutSchemaShouldReturnParserMedium() {
        SqlLineageResult parserResult = createSource("t1", "id", "id");

        FusionResult result = engine.fuse(parserResult, null, false);

        assertEquals(ConfidenceLevel.PARSER_MEDIUM, result.getConfidence());
        assertEquals("parser", result.getParseSource());
    }

    @Test
    @DisplayName("场景3: Parser + AI 一致 → HYBRID")
    void parserAndAiConsistentShouldReturnHybrid() {
        SqlLineageResult parserResult = createSource("t1", "id", "id");
        SqlLineageResult aiResult = createSource("t1", "id", "id");

        FusionResult result = engine.fuse(parserResult, aiResult, true);

        assertEquals(ConfidenceLevel.HYBRID, result.getConfidence());
        assertEquals("hybrid", result.getParseSource());
        assertTrue(result.getConflicts().isEmpty());
    }

    @Test
    @DisplayName("场景4: Parser + AI 冲突 → CONFLICT")
    void parserAndAiConflictShouldReturnConflict() {
        // Parser 结果
        SqlLineageResult parserResult = SqlLineageResult.builder()
                .sourceTables(List.of(
                        LineageTableNode.builder().tableName("t1").type("SOURCE").build()))
                .relations(List.of(
                        LineageRelation.builder()
                                .sourceTable("t1").sourceColumn("id")
                                .targetColumn("id").build()))
                .build();

        // AI 结果 — 不同的映射关系导致冲突
        SqlLineageResult aiResult = SqlLineageResult.builder()
                .sourceTables(List.of(
                        LineageTableNode.builder().tableName("t1").type("SOURCE").build()))
                .relations(List.of(
                        LineageRelation.builder()
                                .sourceTable("t1").sourceColumn("uid")
                                .targetColumn("id").build()))
                .build();

        FusionResult result = engine.fuse(parserResult, aiResult, true);

        assertEquals(ConfidenceLevel.CONFLICT, result.getConfidence());
        assertEquals("hybrid", result.getParseSource());
        assertFalse(result.getConflicts().isEmpty(), "冲突场景应包含冲突描述");
    }

    @Test
    @DisplayName("场景5: 仅 AI（无 Parser）→ AI_MEDIUM")
    void onlyAiShouldReturnAiMedium() {
        SqlLineageResult aiResult = createSource("t1", "id", "id");

        FusionResult result = engine.fuse(null, aiResult, false);

        assertEquals(ConfidenceLevel.AI_MEDIUM, result.getConfidence());
        assertEquals("ai", result.getParseSource());
    }

    @Test
    @DisplayName("场景6: 无任何结果 → AI_LOW")
    void noInputShouldReturnAiLow() {
        FusionResult result = engine.fuse(null, null, false);

        assertEquals(ConfidenceLevel.AI_LOW, result.getConfidence());
        assertEquals("unknown", result.getParseSource());
    }

    @Test
    @DisplayName("融合结果应包含合并后的源表和目标表")
    void fusedResultShouldContainMergedTables() {
        SqlLineageResult parserResult = SqlLineageResult.builder()
                .sourceTables(List.of(
                        LineageTableNode.builder().tableName("t1").type("SOURCE").build()))
                .targetTables(List.of(
                        LineageTableNode.builder().tableName("t2").type("TARGET").build()))
                .relations(List.of(
                        LineageRelation.builder()
                                .sourceTable("t1").sourceColumn("a")
                                .targetTable("t2").targetColumn("b").build()))
                .build();

        SqlLineageResult aiResult = SqlLineageResult.builder()
                .sourceTables(List.of(
                        LineageTableNode.builder().tableName("t1").type("SOURCE").build(),
                        LineageTableNode.builder().tableName("t3").type("SOURCE").build()))
                .relations(List.of(
                        LineageRelation.builder()
                                .sourceTable("t3").sourceColumn("c")
                                .targetTable("t2").targetColumn("d").build()))
                .build();

        FusionResult result = engine.fuse(parserResult, aiResult, true);

        // 源表：t1 来自 parser，t3 来自 AI 补充
        assertEquals(2, result.getSourceTables().size());
        assertTrue(result.getSourceTables().stream().anyMatch(t -> "t1".equals(t.getTableName())));
        assertTrue(result.getSourceTables().stream().anyMatch(t -> "t3".equals(t.getTableName())));

        // 目标表
        assertEquals(1, result.getTargetTables().size());
        assertEquals("t2", result.getTargetTables().get(0).getTableName());

        // 字段关系：合并 parser(1条) + ai(1条) = 2条
        assertNotNull(result.getRelations());
        assertEquals(2, result.getRelations().size());
    }
}
