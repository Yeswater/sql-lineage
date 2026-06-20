package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.FlowNodeLogHelper;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 节点 6：解析 AI 响应
 * <p>
 * 将 AI 返回的 JSON 字符串解析为 {@link SqlLineageResult} 领域对象，
 * 验证字段完整性，为后续持久化做准备。
 *
 * @author wateryes
 */
@Component
public class ParseResponseNode extends AbstractGraphNode {

    private static final Logger log = LoggerFactory.getLogger(ParseResponseNode.class);

    private final ObjectMapper objectMapper;

    @Autowired
    public ParseResponseNode(AnalysisFlowNodeService flowNodeService) {
        super("parse_response", "解析 AI 响应", flowNodeService, 7);
        this.objectMapper = new ObjectMapper();
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        String aiResponse = state.getAiResponse();
        if (aiResponse == null || aiResponse.isBlank()) {
            throw new BusinessException(BizCode.AI_RESPONSE_PARSE_ERROR, "AI 响应为空，无法解析");
        }

        // 清理 AI 响应：去除 markdown 代码块标记（```json、``` 等）
        String cleanedResponse = aiResponse.trim();
        if (cleanedResponse.startsWith("```")) {
            // 移除开头的 ```json 或 ``` 以及结尾的 ```
            cleanedResponse = cleanedResponse.replaceAll("(?s)^```(?:json)?\\s*", "")
                    .replaceAll("(?s)\\s*```$", "")
                    .trim();
            log.debug("AI 响应包含 markdown 代码块标记，已清理");
        }

        try {
            // 解析 JSON
            Map<String, Object> parsed = objectMapper.readValue(cleanedResponse,
                    new TypeReference<Map<String, Object>>() {});

            // 构建 SqlLineageResult
            SqlLineageResult.SqlLineageResultBuilder builder = SqlLineageResult.builder()
                    .originalSql(state.getSqlText())
                    .rawResponse(aiResponse);

            if (parsed.containsKey("summary")) {
                builder.summary(parsed.get("summary").toString());
            }
            if (parsed.containsKey("sqlType")) {
                builder.sqlType(parsed.get("sqlType").toString());
            }
            if (parsed.containsKey("sourceTables")) {
                builder.sourceTables(objectMapper.convertValue(
                        parsed.get("sourceTables"),
                        new TypeReference<List<LineageTableNode>>() {}));
            }
            if (parsed.containsKey("targetTables")) {
                builder.targetTables(objectMapper.convertValue(
                        parsed.get("targetTables"),
                        new TypeReference<List<LineageTableNode>>() {}));
            }
            if (parsed.containsKey("relations")) {
                builder.relations(objectMapper.convertValue(
                        parsed.get("relations"),
                        new TypeReference<List<LineageRelation>>() {}));
            }

            SqlLineageResult aiResult = builder.build();
            aiResult.setSqlMd5(state.getSqlMd5());

            updates.put(LineageStateGraph.KEY_AI_RESULT, aiResult);

        } catch (Exception e) {
            log.error("AI 响应 JSON 解析失败", e);
            throw new BusinessException(BizCode.AI_RESPONSE_PARSE_ERROR,
                    "AI 返回结果解析失败: " + e.getMessage());
        }

        return updates;
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        Object resultObj = result.get(LineageStateGraph.KEY_AI_RESULT);
        if (resultObj instanceof SqlLineageResult r) {
            return buildOutputLog(FlowNodeLogHelper.parsedAiResultOutput(r));
        }
        return buildOutputLog(Map.of("message", "解析完成"));
    }

    @Override
    protected Map<String, Object> buildFailureOutputFields(AnalysisState state) {
        return FlowNodeLogHelper.parseFailedRawOutput(state.getAiResponse());
    }
}
