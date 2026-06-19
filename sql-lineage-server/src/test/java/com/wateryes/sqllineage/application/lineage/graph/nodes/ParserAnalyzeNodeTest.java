package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.ParserLineageAnalysisUseCase;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * ParserAnalyzeNode 单元测试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ParserAnalyzeNode 解析器分析节点测试")
class ParserAnalyzeNodeTest {

    @Mock
    private com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService flowNodeService;

    @Mock
    private ParserLineageAnalysisUseCase parserLineageAnalysisUseCase;

    @InjectMocks
    private ParserAnalyzeNode parserAnalyzeNode;

    @Test
    @DisplayName("SQL 为空时应跳过解析")
    void blankSqlShouldSkip() {
        AnalysisState state = AnalysisState.builder()
                .sqlText("  ")
                .build();

        Map<String, Object> updates = invokeProcess(state);

        assertTrue((Boolean) updates.get(LineageStateGraph.KEY_SKIPPED));
        assertNull(updates.get(LineageStateGraph.KEY_PARSER_RESULT));
    }

    @Test
    @DisplayName("正常 SQL 应写入 parserResult")
    void validSqlShouldProduceParserResult() {
        SqlLineageResult parserResult = SqlLineageResult.builder()
                .summary("规则引擎分析: INSERT")
                .relations(List.of(
                        LineageRelation.builder()
                                .sourceTable("ods.orders")
                                .sourceColumn("id")
                                .targetTable("dwd.orders")
                                .targetColumn("order_id")
                                .build()))
                .build();
        when(parserLineageAnalysisUseCase.analyzeWithoutPersist(anyString(), eq(true)))
                .thenReturn(parserResult);

        AnalysisState state = AnalysisState.builder()
                .sqlText("INSERT INTO dwd.orders SELECT id FROM ods.orders")
                .sqlMd5("abc123")
                .hasSchema(true)
                .build();

        Map<String, Object> updates = invokeProcess(state);

        SqlLineageResult result = (SqlLineageResult) updates.get(LineageStateGraph.KEY_PARSER_RESULT);
        assertNotNull(result);
        assertEquals("abc123", result.getSqlMd5());
        assertEquals(1, result.getRelations().size());
    }

    private Map<String, Object> invokeProcess(AnalysisState state) {
        try {
            var method = ParserAnalyzeNode.class.getDeclaredMethod("processNode", AnalysisState.class);
            method.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, Object> updates = (Map<String, Object>) method.invoke(parserAnalyzeNode, state);
            return updates;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
