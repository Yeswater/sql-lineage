package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.NodeSqlProvenanceEnricher;
import com.wateryes.sqllineage.application.lineage.fusion.ConflictDetector;
import com.wateryes.sqllineage.application.lineage.fusion.LineageFusionEngine;
import com.wateryes.sqllineage.application.lineage.fusion.TableLineageFuser;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.lineage.model.ConfidenceLevel;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FusionResultNode 单元测试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FusionResultNode 融合节点测试")
class FusionResultNodeTest {

    @Mock
    private com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService flowNodeService;

    @Mock
    private NodeSqlProvenanceEnricher provenanceEnricher;

    private FusionResultNode fusionResultNode;

    @BeforeEach
    void setUp() {
        LineageFusionEngine engine = new LineageFusionEngine(
                new TableLineageFuser(), new ColumnLineageFuser(), new ConflictDetector());
        fusionResultNode = new FusionResultNode(flowNodeService, engine, provenanceEnricher);
    }

    @Test
    @DisplayName("Parser + AI 一致时应产出 HYBRID 置信度")
    void consistentParserAndAiShouldFuseToHybrid() {
        SqlLineageResult parserResult = buildResult("t1", "id", "id");
        SqlLineageResult aiResult = buildResult("t1", "id", "id");
        aiResult.setSummary("AI 分析摘要");
        aiResult.setRawResponse("{\"summary\":\"AI\"}");

        AnalysisState state = AnalysisState.builder()
                .sqlText("SELECT id FROM t1")
                .sqlMd5("md5-1")
                .hasSchema(true)
                .parserResult(parserResult)
                .aiResult(aiResult)
                .build();

        Map<String, Object> updates = invokeProcess(state);
        SqlLineageResult merged = (SqlLineageResult) updates.get(LineageStateGraph.KEY_RESULT);

        assertNotNull(merged);
        assertEquals(ConfidenceLevel.HYBRID.name(), merged.getConfidence());
        assertEquals("hybrid", merged.getParseSource());
        assertNotNull(merged.getRelations());
        assertEquals(ConfidenceLevel.HYBRID.name(), merged.getRelations().get(0).getConfidence());
    }

    @Test
    @DisplayName("仅 Parser 有 schema 时应产出 PARSER_HIGH")
    void parserOnlyWithSchemaShouldBeParserHigh() {
        SqlLineageResult parserResult = buildResult("t1", "id", "id");

        AnalysisState state = AnalysisState.builder()
                .sqlText("SELECT id FROM t1")
                .sqlMd5("md5-2")
                .hasSchema(true)
                .parserResult(parserResult)
                .build();

        Map<String, Object> updates = invokeProcess(state);
        SqlLineageResult merged = (SqlLineageResult) updates.get(LineageStateGraph.KEY_RESULT);

        assertEquals(ConfidenceLevel.PARSER_HIGH.name(), merged.getConfidence());
        assertEquals("parser", merged.getParseSource());
    }

    private SqlLineageResult buildResult(String table, String col, String targetCol) {
        return SqlLineageResult.builder()
                .sourceTables(List.of(LineageTableNode.builder().tableName(table).type("SOURCE").build()))
                .relations(List.of(LineageRelation.builder()
                        .sourceTable(table)
                        .sourceColumn(col)
                        .targetColumn(targetCol)
                        .build()))
                .build();
    }

    private Map<String, Object> invokeProcess(AnalysisState state) {
        try {
            var method = FusionResultNode.class.getDeclaredMethod("processNode", AnalysisState.class);
            method.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, Object> updates = (Map<String, Object>) method.invoke(fusionResultNode, state);
            return updates;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
