package com.wateryes.sqllineage.application.lineage;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程节点结构化日志辅助——将 input_data / output_data 序列化为 JSON，供前端人性化展示
 */
public final class FlowNodeLogHelper {

    /** 结构化日志版本号 */
    public static final int LOG_VERSION = 1;

    /** 节点日志中 AI 原始响应最大保留字符数 */
    private static final int RAW_RESPONSE_LOG_MAX = 16000;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Map<String, String> NODE_DESCRIPTIONS = Map.ofEntries(
            Map.entry("normalize_sql", "对原始 SQL 进行规范化（去注释、统一空白与关键字），并计算 MD5 用于去重"),
            Map.entry("check_duplicate", "根据 SQL MD5 检查是否已存在相同分析记录，重复则跳过后续节点"),
            Map.entry("extract_tables", "从 SQL 中提取涉及的表名，供上下文构建与 schema 匹配"),
            Map.entry("build_context", "结合历史分析与元数据构建 AI 上下文提示词"),
            Map.entry("parser_analyze", "调用 SQLGlot / JSqlParser 等传统引擎解析字段级血缘"),
            Map.entry("ai_analyze", "调用大模型分析 SQL 血缘；提示词要求仅输出 JSON，但模型实际可能返回 Markdown 代码块或纯文本"),
            Map.entry("parse_response", "将 AI 原始 JSON 响应解析为领域对象并校验字段完整性"),
            Map.entry("fusion_result", "融合解析器与 AI 结果，标注整体及关系级置信度"),
            Map.entry("persist_result", "将融合后的血缘结果写入 analysis / table_node / relation 表")
    );

    private FlowNodeLogHelper() {
    }

    /**
     * 构建节点输入结构化日志 JSON
     *
     * @param nodeId      节点标识
     * @param displayName 节点显示名
     * @param sqlText     原始 SQL
     * @return JSON 字符串；失败时退回纯文本摘要
     */
    public static String buildInputLog(String nodeId, String displayName, String sqlText) {
        Map<String, Object> payload = baseEnvelope(nodeId, displayName);
        Map<String, Object> input = new LinkedHashMap<>();
        if (sqlText != null) {
            input.put("sqlChars", sqlText.length());
            input.put("sqlText", truncate(sqlText, RAW_RESPONSE_LOG_MAX));
            input.put("sqlPreview", truncate(sqlText, 120));
        } else {
            input.put("sqlChars", 0);
            input.put("sqlText", "");
            input.put("sqlPreview", "");
        }
        payload.put("input", input);
        return serialize(payload, fallbackInput(displayName, sqlText));
    }

    /**
     * 从 flow_node.input_data 提取 SQL 预览（兼容 JSON 结构化日志与旧版纯文本）
     *
     * @param inputData 节点 input_data 字段
     * @return SQL 预览；无法识别时返回空字符串
     */
    public static String extractSqlFromNodeInput(String inputData) {
        if (inputData == null || inputData.isBlank()) {
            return "";
        }
        String trimmed = inputData.trim();
        if (trimmed.startsWith("{")) {
            try {
                Map<String, Object> root = MAPPER.readValue(trimmed, new TypeReference<Map<String, Object>>() {});
                Object input = root.get("input");
                if (input instanceof Map<?, ?> inputMap) {
                    Object preview = inputMap.get("sqlPreview");
                    if (preview != null) {
                        String text = String.valueOf(preview).trim();
                        if (!text.isEmpty()) {
                            return truncate(text, 120);
                        }
                    }
                    Object sqlText = inputMap.get("sqlText");
                    if (sqlText != null) {
                        String text = String.valueOf(sqlText).trim();
                        if (!text.isEmpty()) {
                            return truncate(text, 120);
                        }
                    }
                }
            } catch (Exception ignored) {
                // 退回旧格式解析
            }
        }
        if (trimmed.startsWith("SQL: ")) {
            return truncate(trimmed.substring(5).trim(), 120);
        }
        int sqlIdx = trimmed.indexOf("SQL: ");
        if (sqlIdx >= 0) {
            return truncate(trimmed.substring(sqlIdx + 5).trim(), 120);
        }
        if (com.wateryes.sqllineage.infrastructure.util.SqlStatementValidator.looksLikeErrorMessage(trimmed)) {
            return "";
        }
        if (!com.wateryes.sqllineage.infrastructure.util.SqlStatementValidator.isLikelySql(trimmed)) {
            return "";
        }
        return truncate(trimmed, 120);
    }

    /**
     * 构建节点输出结构化日志 JSON
     *
     * @param nodeId      节点标识
     * @param displayName 节点显示名
     * @param output      输出字段（键值对）
     * @return JSON 字符串
     */
    public static String buildOutputLog(String nodeId, String displayName, Map<String, Object> output) {
        Map<String, Object> payload = baseEnvelope(nodeId, displayName);
        payload.put("output", output != null ? output : Map.of());
        return serialize(payload, output != null ? output.toString() : displayName + " 完成");
    }

    /**
     * 将 AI 血缘结果转为前端可展示的输出字段
     *
     * @param aiResult     AI 解析结果
     * @param rawResponse  AI 原始响应（可选）
     * @return 输出字段 Map
     */
    public static Map<String, Object> aiResultOutput(SqlLineageResult aiResult, String rawResponse) {
        Map<String, Object> output = new LinkedHashMap<>();
        if (aiResult == null) {
            output.put("message", "无 AI 解析结果");
            return output;
        }
        output.put("summary", nullToEmpty(aiResult.getSummary()));
        output.put("sqlType", nullToEmpty(aiResult.getSqlType()));
        output.put("sourceTableCount", sizeOf(aiResult.getSourceTables()));
        output.put("targetTableCount", sizeOf(aiResult.getTargetTables()));
        output.put("relationCount", sizeOf(aiResult.getRelations()));
        output.put("relationsPreview", buildRelationPreview(aiResult.getRelations(), 8));
        output.put("agentView", buildAgentView("AI 分析 Agent", aiResult.getSummary(),
                sizeOf(aiResult.getRelations()), List.of("大模型 JSON 血缘推断")));
        return output;
    }

    /**
     * 将 AI 解析后的结果序列化为节点日志 JSON（仅含格式化 JSON 文本）
     */
    public static Map<String, Object> parsedAiResultOutput(SqlLineageResult aiResult) {
        Map<String, Object> output = new LinkedHashMap<>();
        if (aiResult == null) {
            output.put("parseFailed", true);
            output.put("message", "无 AI 解析结果");
            return output;
        }
        try {
            String json = MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(aiResult);
            output.put("parsedJson", truncate(json, RAW_RESPONSE_LOG_MAX));
            output.put("parsedJsonChars", json.length());
        } catch (JsonProcessingException e) {
            output.put("parseFailed", true);
            output.put("message", "JSON 序列化失败");
        }
        return output;
    }

    /**
     * JSON 解析失败时的原始响应输出
     */
    public static Map<String, Object> parseFailedRawOutput(String rawResponse) {
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("parseFailed", true);
        output.put("rawResponsePreview", truncate(rawResponse != null ? rawResponse : "", RAW_RESPONSE_LOG_MAX));
        output.put("rawResponseChars", rawResponse != null ? rawResponse.length() : 0);
        return output;
    }

    /**
     * AI 调用完成摘要（不含原始响应体）
     */
    public static Map<String, Object> aiInvokeSummaryOutput(String rawResponse) {
        Map<String, Object> output = new LinkedHashMap<>();
        int chars = rawResponse != null ? rawResponse.length() : 0;
        output.put("message", chars > 0
                ? "AI 调用完成，响应 " + chars + " 字符；结构化结果见「解析响应」节点"
                : "AI 无响应内容");
        return output;
    }

    /**
     * 向输出 Map 写入 AI 原始响应预览字段（格式检测 + 原文 + 可选 JSON 美化）
     *
     * @param output      目标 Map
     * @param rawResponse 模型原始输出
     */
    public static void appendRawAiResponseFields(Map<String, Object> output, String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            return;
        }
        String trimmed = rawResponse.trim();
        output.put("rawResponseChars", trimmed.length());
        output.put("rawResponseTruncated", trimmed.length() > RAW_RESPONSE_LOG_MAX);
        output.put("rawResponsePreview", truncate(trimmed, RAW_RESPONSE_LOG_MAX));

        String format = detectRawResponseFormat(trimmed);
        output.put("rawResponseFormat", format);

        String jsonBody = extractJsonBody(trimmed);
        if (jsonBody != null && !jsonBody.isBlank()) {
            output.put("rawResponseFormat", "JSON");
            String pretty = prettyJson(jsonBody);
            if (pretty != null) {
                output.put("rawResponseJsonPreview", truncate(pretty, RAW_RESPONSE_LOG_MAX));
            }
        }
    }

    private static String detectRawResponseFormat(String text) {
        if (text == null || text.isBlank()) {
            return "TEXT";
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            return "MARKDOWN";
        }
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return "JSON";
        }
        return "TEXT";
    }

    private static String extractJsonBody(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceAll("(?s)^```(?:json)?\\s*", "")
                    .replaceAll("(?s)\\s*```$", "")
                    .trim();
        }
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return trimmed;
        }
        return null;
    }

    private static String prettyJson(String jsonBody) {
        try {
            Object parsed = MAPPER.readValue(jsonBody, Object.class);
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(parsed);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 将解析器血缘结果转为输出字段
     *
     * @param parserResult 解析器结果
     * @return 输出字段 Map
     */
    public static Map<String, Object> parserResultOutput(SqlLineageResult parserResult) {
        Map<String, Object> output = new LinkedHashMap<>();
        if (parserResult == null) {
            output.put("message", "解析器无结果");
            return output;
        }
        output.put("summary", nullToEmpty(parserResult.getSummary()));
        output.put("sqlType", nullToEmpty(parserResult.getSqlType()));
        output.put("confidence", nullToEmpty(parserResult.getConfidence()));
        output.put("relationCount", sizeOf(parserResult.getRelations()));
        output.put("relationsPreview", buildRelationPreview(parserResult.getRelations(), 8));
        output.put("agentView", buildAgentView("Parser Agent", parserResult.getSummary(),
                sizeOf(parserResult.getRelations()), List.of("Sidecar/JSqlParser 规则解析")));
        return output;
    }

    /**
     * 将融合结果转为输出字段
     *
     * @param merged 融合后的血缘结果
     * @return 输出字段 Map
     */
    public static Map<String, Object> fusionResultOutput(SqlLineageResult merged) {
        Map<String, Object> output = new LinkedHashMap<>();
        if (merged == null) {
            output.put("message", "融合结果为空");
            return output;
        }
        output.put("confidence", nullToEmpty(merged.getConfidence()));
        output.put("parseSource", nullToEmpty(merged.getParseSource()));
        output.put("summary", nullToEmpty(merged.getSummary()));
        output.put("relationCount", sizeOf(merged.getRelations()));
        output.put("relationsPreview", buildRelationPreview(merged.getRelations(), 8));
        long conflictCount = merged.getRelations() != null
                ? merged.getRelations().stream()
                .filter(r -> "CONFLICT".equals(r.getConfidence())).count()
                : 0;
        List<String> highlights = new ArrayList<>();
        highlights.add("最终置信度: " + nullToEmpty(merged.getConfidence()));
        if (conflictCount > 0) {
            highlights.add("冲突关系: " + conflictCount + " 条");
        }
        output.put("agentView", buildAgentView("融合 Agent", merged.getSummary(),
                sizeOf(merged.getRelations()), highlights));
        return output;
    }

    /**
     * 构建 Agent 协作观点摘要（无额外 LLM 调用）
     */
    public static Map<String, Object> buildAgentView(String role, String summary, int relationCount,
                                                   List<String> highlights) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("role", role);
        view.put("summary", nullToEmpty(summary));
        view.put("relationCount", relationCount);
        view.put("highlights", highlights != null ? highlights : List.of());
        return view;
    }

    private static Map<String, Object> baseEnvelope(String nodeId, String displayName) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("v", LOG_VERSION);
        payload.put("nodeId", nodeId);
        payload.put("nodeLabel", displayName);
        payload.put("description", NODE_DESCRIPTIONS.getOrDefault(nodeId, displayName));
        return payload;
    }

    private static List<Map<String, String>> buildRelationPreview(List<LineageRelation> relations, int limit) {
        List<Map<String, String>> preview = new ArrayList<>();
        if (relations == null || relations.isEmpty()) {
            return preview;
        }
        int count = 0;
        for (LineageRelation rel : relations) {
            if (count >= limit) {
                break;
            }
            Map<String, String> row = new LinkedHashMap<>();
            row.put("sourceTable", nullToEmpty(rel.getSourceTable()));
            row.put("sourceColumn", nullToEmpty(rel.getSourceColumn()));
            row.put("targetTable", nullToEmpty(rel.getTargetTable()));
            row.put("targetColumn", nullToEmpty(rel.getTargetColumn()));
            row.put("relationType", nullToEmpty(rel.getRelationType()));
            preview.add(row);
            count++;
        }
        if (relations.size() > limit) {
            Map<String, String> more = new LinkedHashMap<>();
            more.put("sourceTable", "…");
            more.put("sourceColumn", "还有 " + (relations.size() - limit) + " 条");
            more.put("targetTable", "");
            more.put("targetColumn", "");
            more.put("relationType", "");
            preview.add(more);
        }
        return preview;
    }

    private static String serialize(Map<String, Object> payload, String fallback) {
        try {
            return MAPPER.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            return fallback;
        }
    }

    private static String fallbackInput(String displayName, String sqlText) {
        return displayName + " | SQL: " + truncate(sqlText, 80);
    }

    private static int sizeOf(List<?> list) {
        return list != null ? list.size() : 0;
    }

    private static String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    /**
     * 截断文本
     */
    public static String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
