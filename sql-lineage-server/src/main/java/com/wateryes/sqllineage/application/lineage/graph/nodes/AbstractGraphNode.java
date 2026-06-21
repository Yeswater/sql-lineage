package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.FlowNodeLogHelper;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;

/**
 * 抽象图节点——提供流程状态跟踪的基础能力
 * <p>
 * 每个 Graph 节点继承此类，实现 {@link NodeAction} 接口，
 * 在 {@link #processNode(AnalysisState)} 中实现具体业务逻辑，
 * 父类负责自动记录 flow_node 的生命周期（PENDING → RUNNING → COMPLETED / FAILED / SKIPPED）
 * 以及执行耗时。
 *
 * @author wateryes
 */
@Slf4j
public abstract class AbstractGraphNode implements NodeAction {

    /** 节点标识（如 "normalize_sql"） */
    protected final String nodeId;

    /** 节点显示名称（如 "SQL 规范化"，用于前端展示） */
    protected final String displayName;

    /** 节点执行顺序（1-7，用于前端排序展示） */
    protected final int nodeOrder;

    protected final AnalysisFlowNodeService flowNodeService;

    protected AbstractGraphNode(String nodeId, String displayName, AnalysisFlowNodeService flowNodeService, int nodeOrder) {
        this.nodeId = nodeId;
        this.displayName = displayName;
        this.nodeOrder = nodeOrder;
        this.flowNodeService = flowNodeService;
    }

    /**
     * 子类实现具体的节点处理逻辑
     *
     * @param state 当前状态
     * @return 需要更新的状态字段
     */
    protected abstract Map<String, Object> processNode(AnalysisState state);

    /**
     * 节点执行入口——由 StateGraph 调用（实现 NodeAction 接口）
     * <p>
     * 负责：从 OverAllState 提取字段 → 创建 flow_node 并标记 RUNNING
     * → 执行业务逻辑 → 标记完成/失败/跳过 → 返回更新到状态
     */
    @Override
    public Map<String, Object> apply(OverAllState overallState) throws Exception {
        AnalysisState state = extractState(overallState);
        Map<String, Object> updates = new HashMap<>();

        // 创建或更新流程节点
        Long nodeIdDb = createOrUpdateNode(state);

        long startMs = System.currentTimeMillis();
        try {
            updates.put("flowNodeId", nodeIdDb);
            updates.put("flowNodeName", nodeId);

            // 调用子类具体逻辑
            Map<String, Object> result = processNode(state);

            // 合并更新
            updates.putAll(result);

            // 检查是否跳过
            Object skipped = result.get("skipped");
            if (Boolean.TRUE.equals(skipped)) {
                String skipReason = (String) result.getOrDefault("skipReason", "已跳过");
                flowNodeService.markSkipped(nodeIdDb, skipReason);
                log.debug("[Graph] 节点 {} 已跳过: {}", nodeId, skipReason);
            } else {
                long durationMs = System.currentTimeMillis() - startMs;
                String outputSummary = buildOutputSummary(result);
                flowNodeService.markCompleted(nodeIdDb, outputSummary, durationMs);
                log.debug("[Graph] 节点 {} 完成 ({}ms)", nodeId, durationMs);
            }

        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - startMs;
            String errorMsg = e.getMessage() != null ? e.getMessage() : "未知错误";
            String failureOutput = buildFailureOutputLog(state);
            flowNodeService.markFailed(nodeIdDb, errorMsg, durationMs, failureOutput);
            log.error("[Graph] 节点 {} 失败: {}", nodeId, errorMsg, e);

            updates.put("error", errorMsg);
            updates.put("errorType", e.getClass().getSimpleName());

            // 重新抛出异常，使 Graph invoke 向上传播，
            // 让 SqlLineageOrchestratorService 可以捕获并写入 error_log 表
            throw e;
        }

        // try 块正常完成时返回更新结果；异常时已重新抛出
        return updates;
    }

    /**
     * 从 OverAllState 中提取 AnalysisState 字段
     */
    @SuppressWarnings("unchecked")
    private AnalysisState extractState(OverAllState overallState) {
        AnalysisState state = new AnalysisState();
        state.setTaskId((String) overallState.value(LineageStateGraph.KEY_TASK_ID).orElse(null));
        state.setSqlText((String) overallState.value(LineageStateGraph.KEY_SQL_TEXT).orElse(null));
        Object sqlIndexVal = overallState.value(LineageStateGraph.KEY_SQL_INDEX).orElse(0);
        state.setSqlIndex(sqlIndexVal instanceof Number number ? number.intValue() : 0);
        state.setSqlMd5((String) overallState.value(LineageStateGraph.KEY_SQL_MD5).orElse(null));
        state.setNormalizedSql((String) overallState.value(LineageStateGraph.KEY_NORMALIZED_SQL).orElse(null));
        state.setAiResponse((String) overallState.value(LineageStateGraph.KEY_AI_RESPONSE).orElse(null));
        state.setContextPrompt((String) overallState.value(LineageStateGraph.KEY_CONTEXT_PROMPT).orElse(null));
        state.setRouteReason((String) overallState.value(LineageStateGraph.KEY_ROUTE_REASON).orElse(null));
        state.setComplexityTier((String) overallState.value(LineageStateGraph.KEY_COMPLEXITY_TIER).orElse(null));
        state.setError((String) overallState.value(LineageStateGraph.KEY_ERROR).orElse(null));
        state.setDuplicate(Boolean.TRUE.equals(
                overallState.value(LineageStateGraph.KEY_IS_DUPLICATE).orElse(false)));
        state.setSkipped(Boolean.TRUE.equals(
                overallState.value(LineageStateGraph.KEY_SKIPPED).orElse(false)));
        state.setSkipReason((String) overallState.value(LineageStateGraph.KEY_SKIP_REASON).orElse(null));
        state.setHasSchema(Boolean.TRUE.equals(
                overallState.value(LineageStateGraph.KEY_HAS_SCHEMA).orElse(false)));
        state.setTableNames((java.util.Set<String>) overallState.value(LineageStateGraph.KEY_TABLE_NAMES)
                .orElse(new java.util.HashSet<>()));
        state.setParserResult((SqlLineageResult) overallState.value(LineageStateGraph.KEY_PARSER_RESULT).orElse(null));
        state.setAiResult((SqlLineageResult) overallState.value(LineageStateGraph.KEY_AI_RESULT).orElse(null));
        state.setResult((SqlLineageResult) overallState.value(LineageStateGraph.KEY_RESULT).orElse(null));
        Object analysisId = overallState.value(LineageStateGraph.KEY_ANALYSIS_ID).orElse(null);
        if (analysisId instanceof Long id) {
            state.setAnalysisId(id);
        }
        return state;
    }

    /**
     * 创建或复用流程节点记录
     */
    private Long createOrUpdateNode(AnalysisState state) {
        if (state.getFlowNodeId() != null) {
            flowNodeService.markRunning(state.getFlowNodeId());
            return state.getFlowNodeId();
        }
        String inputSummary = buildInputLog(state);
        String flowTaskId = AnalysisFlowNodeService.buildSubTaskId(state.getTaskId(), state.getSqlIndex());
        Long nodeIdDb = flowNodeService.createNode(flowTaskId, nodeId, nodeOrder, inputSummary);
        flowNodeService.markRunning(nodeIdDb);
        return nodeIdDb;
    }

    /**
     * 构建输入结构化日志（写入 flow_node.input_data）
     */
    protected String buildInputLog(AnalysisState state) {
        return FlowNodeLogHelper.buildInputLog(nodeId, displayName, state.getSqlText());
    }

    /**
     * 构建输出结构化日志（写入 flow_node.output_data）
     */
    protected String buildOutputLog(Map<String, Object> outputFields) {
        return FlowNodeLogHelper.buildOutputLog(nodeId, displayName, outputFields);
    }

    /**
     * 节点失败时的输出字段（子类可覆盖，如 JSON 解析失败输出原始响应）
     */
    protected Map<String, Object> buildFailureOutputFields(AnalysisState state) {
        return Map.of();
    }

    private String buildFailureOutputLog(AnalysisState state) {
        Map<String, Object> fields = buildFailureOutputFields(state);
        if (fields == null || fields.isEmpty()) {
            return null;
        }
        return buildOutputLog(fields);
    }

    /**
     * 构建输出摘要（用于 flow_node 的 output_data）
     */
    protected String buildOutputSummary(Map<String, Object> result) {
        return buildOutputLog(Map.of("message", "节点执行完成"));
    }

    /**
     * 截断文本
     */
    protected static String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
