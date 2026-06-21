package com.wateryes.sqllineage.application.lineage.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.OverAllStateFactory;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import com.wateryes.sqllineage.application.lineage.graph.nodes.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Spring AI Alibaba StateGraph 定义——SQL 血缘分析流程编排
 * <p>
 * 定义分析流程的有向无环图（DAG）：
 * <pre>
 * START → NormalizeSQL → CheckDuplicate ──重复──→ SKIP_END
 *                                      └──不重复──→ ExtractTables → BuildContext
 *                                            → ParserAnalyze → AiAnalyze → ParseResponse
 *                                            → FusionResult → PersistResult → END
 * </pre>
 */
@Configuration
public class LineageStateGraph {

    private static final Logger log = LoggerFactory.getLogger(LineageStateGraph.class);

    /* ========== 图状态键常量 ========== */

    public static final String KEY_TASK_ID = "taskId";
    public static final String KEY_SQL_TEXT = "sqlText";
    public static final String KEY_SQL_INDEX = "sqlIndex";
    public static final String KEY_SQL_MD5 = "sqlMd5";
    public static final String KEY_NORMALIZED_SQL = "normalizedSql";
    public static final String KEY_IS_DUPLICATE = "isDuplicate";
    public static final String KEY_TABLE_NAMES = "tableNames";
    public static final String KEY_CONTEXT_PROMPT = "contextPrompt";
    public static final String KEY_HAS_SCHEMA = "hasSchema";
    public static final String KEY_PARSER_RESULT = "parserResult";
    public static final String KEY_AI_RESPONSE = "aiResponse";
    public static final String KEY_AI_RESULT = "aiResult";
    public static final String KEY_RESULT = "result";
    public static final String KEY_ANALYSIS_ID = "analysisId";
    public static final String KEY_ERROR = "error";
    public static final String KEY_SKIPPED = "skipped";
    public static final String KEY_SKIP_REASON = "skipReason";
    public static final String KEY_ENABLE_AI = "enableAi";
    public static final String KEY_SKIP_AI = "skipAi";
    public static final String KEY_ROUTE_REASON = "routeReason";
    public static final String KEY_COMPLEXITY_TIER = "complexityTier";

    /* ========== 节点 ID 常量 ========== */

    public static final String NODE_NORMALIZE = "normalize_sql";
    public static final String NODE_CHECK_DUP = "check_duplicate";
    public static final String NODE_EXTRACT = "extract_tables";
    public static final String NODE_BUILD_CTX = "build_context";
    public static final String NODE_PARSER_ANALYZE = "parser_analyze";
    public static final String NODE_AI_ANALYZE = "ai_analyze";
    public static final String NODE_PARSE = "parse_response";
    public static final String NODE_FUSION = "fusion_result";
    public static final String NODE_PERSIST = "persist_result";

    /** 跳过终点（重复 SQL 时跳转至此处） */
    public static final String SKIP_END = "skip_end";

    /**
     * 所有状态 key 的名称数组，用于统一注册策略
     */
    private static final String[] ALL_STATE_KEYS = {
            KEY_TASK_ID, KEY_SQL_TEXT, KEY_SQL_INDEX, KEY_SQL_MD5,
            KEY_NORMALIZED_SQL, KEY_IS_DUPLICATE, KEY_TABLE_NAMES,
            KEY_CONTEXT_PROMPT, KEY_HAS_SCHEMA, KEY_PARSER_RESULT,
            KEY_AI_RESPONSE, KEY_AI_RESULT, KEY_RESULT, KEY_ANALYSIS_ID,
            KEY_ERROR, KEY_SKIPPED, KEY_SKIP_REASON, KEY_ENABLE_AI, KEY_SKIP_AI,
            KEY_ROUTE_REASON, KEY_COMPLEXITY_TIER
    };

    /**
     * 构建 SQL 血缘分析 StateGraph（线程安全单例）
     */
    @Bean("lineageGraph")
    public StateGraph lineageStateGraph(NormalizeSqlNode normalizeNode,
                                         CheckDuplicateNode duplicateNode,
                                         ExtractTablesNode extractNode,
                                         BuildContextNode contextNode,
                                         ParserAnalyzeNode parserAnalyzeNode,
                                         AiAnalyzeNode aiNode,
                                         ParseResponseNode parseNode,
                                         FusionResultNode fusionNode,
                                         PersistResultNode persistNode) throws GraphStateException {

        StateGraph graph = new StateGraph(createStateFactory());

        graph.addNode(NODE_NORMALIZE, AsyncNodeAction.node_async(normalizeNode));
        graph.addNode(NODE_CHECK_DUP, AsyncNodeAction.node_async(duplicateNode));
        graph.addNode(NODE_EXTRACT, AsyncNodeAction.node_async(extractNode));
        graph.addNode(NODE_BUILD_CTX, AsyncNodeAction.node_async(contextNode));
        graph.addNode(NODE_PARSER_ANALYZE, AsyncNodeAction.node_async(parserAnalyzeNode));
        graph.addNode(NODE_AI_ANALYZE, AsyncNodeAction.node_async(aiNode));
        graph.addNode(NODE_PARSE, AsyncNodeAction.node_async(parseNode));
        graph.addNode(NODE_FUSION, AsyncNodeAction.node_async(fusionNode));
        graph.addNode(NODE_PERSIST, AsyncNodeAction.node_async(persistNode));

        graph.addEdge(StateGraph.START, NODE_NORMALIZE);
        graph.addEdge(NODE_NORMALIZE, NODE_CHECK_DUP);

        graph.addConditionalEdges(NODE_CHECK_DUP,
                (AsyncEdgeAction) (OverAllState state) -> {
                    boolean isDuplicate = state.value(KEY_IS_DUPLICATE)
                            .map(v -> Boolean.TRUE.equals(v)).orElse(false);
                    boolean skipped = state.value(KEY_SKIPPED)
                            .map(v -> Boolean.TRUE.equals(v)).orElse(false);
                    String route = (isDuplicate || skipped) ? SKIP_END : NODE_EXTRACT;
                    return CompletableFuture.completedFuture(route);
                },
                Map.of(
                        NODE_EXTRACT, NODE_EXTRACT,
                        SKIP_END, StateGraph.END
                )
        );

        graph.addEdge(NODE_EXTRACT, NODE_BUILD_CTX);
        graph.addEdge(NODE_BUILD_CTX, NODE_PARSER_ANALYZE);

        graph.addConditionalEdges(NODE_PARSER_ANALYZE,
                (AsyncEdgeAction) (OverAllState state) -> {
                    boolean enableAi = state.value(KEY_ENABLE_AI)
                            .map(v -> !Boolean.FALSE.equals(v)).orElse(true);
                    String route = enableAi ? NODE_AI_ANALYZE : NODE_FUSION;
                    return CompletableFuture.completedFuture(route);
                },
                Map.of(
                        NODE_AI_ANALYZE, NODE_AI_ANALYZE,
                        NODE_FUSION, NODE_FUSION
                )
        );

        graph.addConditionalEdges(NODE_AI_ANALYZE,
                (AsyncEdgeAction) (OverAllState state) -> {
                    boolean skipAi = state.value(KEY_SKIP_AI)
                            .map(v -> Boolean.TRUE.equals(v)).orElse(false);
                    String route = skipAi ? NODE_FUSION : NODE_PARSE;
                    return CompletableFuture.completedFuture(route);
                },
                Map.of(
                        NODE_PARSE, NODE_PARSE,
                        NODE_FUSION, NODE_FUSION
                )
        );

        graph.addEdge(NODE_PARSE, NODE_FUSION);
        graph.addEdge(NODE_FUSION, NODE_PERSIST);
        graph.addEdge(NODE_PERSIST, StateGraph.END);

        log.info("SQL 血缘分析 StateGraph 构建完成，节点数=9，边数=12（含 3 条件边）");
        return graph;
    }

    private static OverAllStateFactory createStateFactory() {
        return () -> {
            OverAllState state = new OverAllState();
            ReplaceStrategy strategy = new ReplaceStrategy();
            for (String key : ALL_STATE_KEYS) {
                state.registerKeyAndStrategy(key, strategy);
            }
            return state;
        };
    }

    /**
     * 构建图执行的初始输入
     */
    public static Map<String, Object> buildInput(String taskId, String sqlText, int index) {
        return buildInput(taskId, sqlText, index, true);
    }

    /**
     * 构建图执行的初始输入（可指定是否启用 AI）
     *
     * @param taskId   任务 ID
     * @param sqlText  SQL 文本
     * @param index    SQL 索引
     * @param enableAi 是否启用 AI 分析
     * @return 图初始状态
     */
    public static Map<String, Object> buildInput(String taskId, String sqlText, int index, boolean enableAi) {
        Map<String, Object> input = new HashMap<>();
        input.put(KEY_TASK_ID, taskId);
        input.put(KEY_SQL_TEXT, sqlText);
        input.put(KEY_SQL_INDEX, index);
        input.put(KEY_ENABLE_AI, enableAi);
        return input;
    }
}
