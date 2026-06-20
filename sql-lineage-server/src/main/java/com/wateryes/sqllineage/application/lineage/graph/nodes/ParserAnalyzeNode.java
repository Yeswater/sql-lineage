package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.FlowNodeLogHelper;
import com.wateryes.sqllineage.application.lineage.ParserLineageAnalysisUseCase;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 节点 5：解析器血缘分析
 * <p>
 * 调用 {@link ParserLineageAnalysisUseCase#analyzeWithoutPersist(String)} 产出 parserResult，
 * 供后续融合节点与 AI 结果交叉验证。
 */
@Component
public class ParserAnalyzeNode extends AbstractGraphNode {

    private final ParserLineageAnalysisUseCase parserLineageAnalysisUseCase;

    @Autowired
    public ParserAnalyzeNode(AnalysisFlowNodeService flowNodeService,
                             ParserLineageAnalysisUseCase parserLineageAnalysisUseCase) {
        super("parser_analyze", "解析器分析", flowNodeService, 5);
        this.parserLineageAnalysisUseCase = parserLineageAnalysisUseCase;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();
        String sqlText = state.getSqlText();
        if (sqlText == null || sqlText.isBlank()) {
            updates.put(LineageStateGraph.KEY_SKIPPED, true);
            updates.put(LineageStateGraph.KEY_SKIP_REASON, "SQL 为空，跳过解析器分析");
            return updates;
        }

        SqlLineageResult parserResult = parserLineageAnalysisUseCase.analyzeWithoutPersist(
                sqlText, state.isHasSchema());
        if (parserResult != null) {
            parserResult.setSqlMd5(state.getSqlMd5());
            parserResult.setOriginalSql(sqlText);
        }
        updates.put(LineageStateGraph.KEY_PARSER_RESULT, parserResult);
        return updates;
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        Object parserResult = result.get(LineageStateGraph.KEY_PARSER_RESULT);
        if (parserResult instanceof SqlLineageResult r) {
            return buildOutputLog(FlowNodeLogHelper.parserResultOutput(r));
        }
        return buildOutputLog(Map.of("message", "解析器无结果"));
    }
}
