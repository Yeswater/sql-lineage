package com.wateryes.sqllineage.application.lineage.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.OverAllStateFactory;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.action.NodeAction;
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
 *                                      └──不重复──→ ExtractTables → BuildContext → AiAnalyze → ParseResponse → PersistResult → END
 * </pre>
 * <p>
 * 线程安全设计：本配置只暴露 {@link StateGraph} 作为线程安全的图定义单例，
 * 调用方在每次执行时调用 {@link StateGraph#compile()} 获取新的执行实例。
 * 自定义的 {@link OverAllStateFactory} 预注册了所有状态 key 的策略，
 * 确保 {@link OverAllState#input(Map)} 能正确写入数据。
 *
 * @author wateryes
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
    public static final String KEY_AI_RESPONSE = "aiResponse";
    public static final String KEY_RESULT = "result";
    public static final String KEY_ANALYSIS_ID = "analysisId";
    public static final String KEY_ERROR = "error";
    public static final String KEY_SKIPPED = "skipped";
    public static final String KEY_SKIP_REASON = "skipReason";

    /* ========== 节点 ID 常量 ========== */

    public static final String NODE_NORMALIZE = "normalize_sql";
    public static final String NODE_CHECK_DUP = "check_duplicate";
    public static final String NODE_EXTRACT = "extract_tables";
    public static final String NODE_BUILD_CTX = "build_context";
    public static final String NODE_AI_ANALYZE = "ai_analyze";
    public static final String NODE_PARSE = "parse_response";
    public static final String NODE_PERSIST = "persist_result";

    /** 跳过终点（重复 SQL 时跳转至此处） */
    public static final String SKIP_END = "skip_end";

    /**
     * 所有状态 key 的名称数组，用于统一注册策略
     */
    private static final String[] ALL_STATE_KEYS = {
            KEY_TASK_ID, KEY_SQL_TEXT, KEY_SQL_INDEX, KEY_SQL_MD5,
            KEY_NORMALIZED_SQL, KEY_IS_DUPLICATE, KEY_AI_RESPONSE,
            KEY_RESULT, KEY_ANALYSIS_ID, KEY_ERROR, KEY_SKIPPED, KEY_SKIP_REASON
    };

    /**
     * 构建 SQL 血缘分析 StateGraph（线程安全单例）
     * <p>
     * 使用自定义的 {@link OverAllStateFactory}，预注册所有状态 key 的
     * {@link ReplaceStrategy}，确保 {@link OverAllState#input(Map)}
     * 不会过滤外部传入的 key，同时让 {@code updateState()} 的 key 校验通过。
     */
    @Bean("lineageGraph")
    public StateGraph lineageStateGraph(NormalizeSqlNode normalizeNode,
                                         CheckDuplicateNode duplicateNode,
                                         ExtractTablesNode extractNode,
                                         BuildContextNode contextNode,
                                         AiAnalyzeNode aiNode,
                                         ParseResponseNode parseNode,
                                         PersistResultNode persistNode) throws GraphStateException {

        StateGraph graph = new StateGraph(createStateFactory());

        // 1. 添加所有节点（包装为异步执行）
        graph.addNode(NODE_NORMALIZE, AsyncNodeAction.node_async(normalizeNode));
        graph.addNode(NODE_CHECK_DUP, AsyncNodeAction.node_async(duplicateNode));
        graph.addNode(NODE_EXTRACT, AsyncNodeAction.node_async(extractNode));
        graph.addNode(NODE_BUILD_CTX, AsyncNodeAction.node_async(contextNode));
        graph.addNode(NODE_AI_ANALYZE, AsyncNodeAction.node_async(aiNode));
        graph.addNode(NODE_PARSE, AsyncNodeAction.node_async(parseNode));
        graph.addNode(NODE_PERSIST, AsyncNodeAction.node_async(persistNode));

        // 2. 定义边
        graph.addEdge(StateGraph.START, NODE_NORMALIZE);
        graph.addEdge(NODE_NORMALIZE, NODE_CHECK_DUP);

        // 条件边：CheckDuplicate → (重复 → SKIP_END, 不重复 → ExtractTables)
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
        graph.addEdge(NODE_BUILD_CTX, NODE_AI_ANALYZE);
        graph.addEdge(NODE_AI_ANALYZE, NODE_PARSE);
        graph.addEdge(NODE_PARSE, NODE_PERSIST);
        graph.addEdge(NODE_PERSIST, StateGraph.END);

        log.info("SQL 血缘分析 StateGraph 构建完成，节点数=7，边数=8（含 1 条件边）");
        return graph;
    }

    /**
     * 创建自定义 OverAllState 工厂
     * <p>
     * 创建的 {@link OverAllState} 预注册了 {@link #ALL_STATE_KEYS} 中
     * 所有 key 的 {@link ReplaceStrategy}，外加默认的 "input" key。
     * 这样 {@code input(Map)} 不会过滤数据，且 {@code updateState()} 的
     * key 校验也能通过。
     */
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
        Map<String, Object> input = new HashMap<>();
        input.put(KEY_TASK_ID, taskId);
        input.put(KEY_SQL_TEXT, sqlText);
        input.put(KEY_SQL_INDEX, index);
        return input;
    }
}
