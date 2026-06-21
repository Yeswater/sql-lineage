package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.FlowNodeLogHelper;
import com.wateryes.sqllineage.application.lineage.LineageConfidenceSupport;
import com.wateryes.sqllineage.application.lineage.NodeSqlProvenanceEnricher;
import com.wateryes.sqllineage.application.lineage.fusion.LineageFusionEngine;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.lineage.model.FusionResult;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 节点 8：融合解析器与 AI 血缘结果
 * <p>
 * 调用 {@link LineageFusionEngine#fuse} 合并 parserResult 与 aiResult，
 * 标注整体及关系级置信度后写入 state.result。
 */
@Component
public class FusionResultNode extends AbstractGraphNode {

    private final LineageFusionEngine fusionEngine;

    private final NodeSqlProvenanceEnricher provenanceEnricher;

    @Autowired
    public FusionResultNode(AnalysisFlowNodeService flowNodeService,
                            LineageFusionEngine fusionEngine,
                            NodeSqlProvenanceEnricher provenanceEnricher) {
        super("fusion_result", "融合结果", flowNodeService, 8);
        this.fusionEngine = fusionEngine;
        this.provenanceEnricher = provenanceEnricher;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        SqlLineageResult parserResult = state.getParserResult();
        SqlLineageResult aiResult = state.getAiResult();
        FusionResult fusion = fusionEngine.fuse(parserResult, aiResult, state.isHasSchema());

        SqlLineageResult merged = SqlLineageResult.builder()
                .originalSql(state.getSqlText())
                .sqlMd5(state.getSqlMd5())
                .rawResponse(aiResult != null ? aiResult.getRawResponse() : null)
                .summary(resolveSummary(parserResult, aiResult, fusion))
                .sqlType(resolveSqlType(parserResult, aiResult))
                .sourceTables(fusion.getSourceTables())
                .targetTables(fusion.getTargetTables())
                .relations(fusion.getRelations())
                .confidence(fusion.getConfidence() != null ? fusion.getConfidence().name() : null)
                .parseSource(fusion.getParseSource())
                .build();

        LineageConfidenceSupport.annotateFusionRelations(
                merged.getRelations(), parserResult, aiResult, fusion, state.isHasSchema());

        provenanceEnricher.enrich(merged);

        updates.put(LineageStateGraph.KEY_RESULT, merged);
        return updates;
    }

    private String resolveSummary(SqlLineageResult parserResult, SqlLineageResult aiResult, FusionResult fusion) {
        if (aiResult != null && aiResult.getSummary() != null && !aiResult.getSummary().isBlank()) {
            return aiResult.getSummary();
        }
        if (parserResult != null && parserResult.getSummary() != null) {
            return parserResult.getSummary();
        }
        return "血缘融合完成，置信度=" + (fusion.getConfidence() != null ? fusion.getConfidence().name() : "未知");
    }

    private String resolveSqlType(SqlLineageResult parserResult, SqlLineageResult aiResult) {
        if (aiResult != null && aiResult.getSqlType() != null) {
            return aiResult.getSqlType();
        }
        if (parserResult != null) {
            return parserResult.getSqlType();
        }
        return null;
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        Object merged = result.get(LineageStateGraph.KEY_RESULT);
        if (merged instanceof SqlLineageResult r) {
            return buildOutputLog(FlowNodeLogHelper.fusionResultOutput(r));
        }
        return buildOutputLog(Map.of("message", "融合完成"));
    }
}
