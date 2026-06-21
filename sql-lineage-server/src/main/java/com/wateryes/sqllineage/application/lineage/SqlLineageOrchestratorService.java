package com.wateryes.sqllineage.application.lineage;

import com.alibaba.cloud.ai.graph.StateGraph;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * SQL 血缘分析多线程编排服务（基于 Spring AI Alibaba StateGraph）
 * <p>
 * 核心职责：
 * <ul>
 *   <li>多线程并发处理批量 SQL 分析</li>
 *   <li>每个 SQL 在独立的 StateGraph 实例中执行</li>
 *   <li>Graph 自动管理流程节点状态、错误记录、去重检查</li>
 *   <li>超时控制（单条 SQL 分析超过阈值自动失败）</li>
 *   <li>错误自动记录到 error_log 表</li>
 * </ul>
 *
 * @author wateryes
 */
@Service
public class SqlLineageOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(SqlLineageOrchestratorService.class);

    /** 单条 SQL 分析超时（秒） */
    private static final long SQL_ANALYSIS_TIMEOUT_SECONDS = 120;

    @Autowired
    @Qualifier("sqlAnalysisExecutor")
    private ThreadPoolTaskExecutor sqlAnalysisExecutor;

    @Autowired
    @Qualifier("lineageGraph")
    private StateGraph lineageStateGraph;

    @Autowired
    private LineageAnalysisPort lineageAnalysisPort;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private AnalysisErrorLogService errorLogService;

    @Autowired
    private AnalysisFlowNodeService flowNodeService;

    @Autowired
    private AnalyzeModeRouter analyzeModeRouter;

    /**
     * 异步提交批量分析，立即返回 taskId
     *
     * @param sqlTexts SQL 列表
     * @param taskName 任务名称
     * @return 任务 ID
     */
    public String submitBatchAnalyzeAsync(List<String> sqlTexts, String taskName) {
        var task = taskService.createTask(taskName);
        String taskId = task.getTaskId();
        taskService.updateTaskStatus(taskId, "RUNNING");
        taskService.setTotalCount(taskId, sqlTexts.size());

        log.info("异步提交批量分析: taskId={}, sqlCount={}", taskId, sqlTexts.size());

        Long startNodeId = flowNodeService.createNode(taskId, "BATCH_START", 0,
                "批量分析共 " + sqlTexts.size() + " 条 SQL");

        CompletableFuture.runAsync(() -> runBatchAnalyze(taskId, sqlTexts, startNodeId), sqlAnalysisExecutor);
        return taskId;
    }

    private void runBatchAnalyze(String taskId, List<String> sqlTexts, Long startNodeId) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (int i = 0; i < sqlTexts.size(); i++) {
            String sqlText = sqlTexts.get(i);
            int index = i;
            futures.add(CompletableFuture.runAsync(
                    () -> processSingleSqlWithGraph(taskId, sqlText, index), sqlAnalysisExecutor));
        }

        CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        try {
            allOf.get(SQL_ANALYSIS_TIMEOUT_SECONDS * sqlTexts.size(), TimeUnit.SECONDS);
            taskService.finalizeBatchTask(taskId);
            log.info("批量分析完成（StateGraph）: taskId={}", taskId);
        } catch (Exception e) {
            taskService.setTaskError(taskId, "批量分析超时或异常: " + e.getMessage());
            log.error("批量分析失败（StateGraph）: taskId={}", taskId, e);
        }

        flowNodeService.markCompleted(startNodeId,
                "批量分析完成，总 " + sqlTexts.size() + " 条", 0L);
    }

    /**
     * 批量处理多条 SQL 的血缘分析（同步阻塞，供内部或测试使用）
     * <p>
     * 每条 SQL 独立提交到线程池并行处理，每条 SQL 运行独立的 StateGraph 实例。
     *
     * @param sqlTexts SQL 列表
     * @param taskName 任务名称
     * @return 任务 ID
     */
    public String batchAnalyze(List<String> sqlTexts, String taskName) {
        // 1. 创建任务
        var task = taskService.createTask(taskName);
        String taskId = task.getTaskId();
        taskService.updateTaskStatus(taskId, "RUNNING");
        taskService.setTotalCount(taskId, sqlTexts.size());

        log.info("开始批量分析（StateGraph）: taskId={}, sqlCount={}", taskId, sqlTexts.size());

        // 2. 创建流程起始节点
        Long startNodeId = flowNodeService.createNode(taskId, "BATCH_START", 0,
                "批量分析共 " + sqlTexts.size() + " 条 SQL");

        // 3. 并发提交每条 SQL 到 StateGraph 执行
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (int i = 0; i < sqlTexts.size(); i++) {
            String sqlText = sqlTexts.get(i);
            int index = i;

            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                processSingleSqlWithGraph(taskId, sqlText, index);
            }, sqlAnalysisExecutor);

            futures.add(future);
        }

        // 4. 等待所有任务完成
        CompletableFuture<Void> allOf = CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0]));

        try {
            allOf.get(SQL_ANALYSIS_TIMEOUT_SECONDS * 2, TimeUnit.SECONDS);
            taskService.finalizeBatchTask(taskId);
            log.info("批量分析完成（StateGraph）: taskId={}", taskId);
        } catch (Exception e) {
            taskService.setTaskError(taskId, "批量分析超时或异常: " + e.getMessage());
            log.error("批量分析失败（StateGraph）: taskId={}", taskId, e);
        }

        // 5. 标记批处理完成节点
        flowNodeService.markCompleted(startNodeId,
                "批量分析完成，总 " + sqlTexts.size() + " 条", 0L);

        return taskId;
    }

    /**
     * 使用 StateGraph 处理单条 SQL 分析
     * <p>
     * 每个 SQL 创建独立的 Graph 执行实例，Graph 内部自动完成：
     * 1. SQL 规范化 → 2. MD5 去重检查 → 3. 提取表名 → 4. 构建上下文
     * → 5. AI 分析 → 6. 解析响应 → 7. 持久化结果
     */
    private void processSingleSqlWithGraph(String taskId, String sqlText, int index) {
        String subTaskId = AnalysisFlowNodeService.buildSubTaskId(taskId, index);
        try {
            AnalyzeModeRouter.RouteDecision route = analyzeModeRouter.resolve(sqlText);
            Map<String, Object> input = LineageStateGraph.buildInput(taskId, sqlText, index, route.enableAi());
            input.put(LineageStateGraph.KEY_ROUTE_REASON, route.reason());
            input.put(LineageStateGraph.KEY_COMPLEXITY_TIER, route.complexity().name());
            lineageStateGraph.compile().invoke(input);

            flowNodeService.recordGraphEnd(subTaskId, "COMPLETED", "StateGraph 执行到达 END");
            taskService.incrementCounts(taskId, 0, 1, 0, 0);
            log.info("SQL 分析成功（StateGraph）: index={}, sql={}",
                    index, truncate(sqlText, 80));

        } catch (Exception e) {
            // Graph 执行异常，记录错误到 error_log 表
            String errorMsg = e.getMessage() != null ? e.getMessage() : "Graph 执行异常";
            taskService.incrementCounts(taskId, 0, 0, 1, 0);

            // 根据异常类型确定错误类型
            String errorType = determineErrorType(e);

            errorLogService.recordError(taskId, sqlText, null,
                    errorType, errorMsg, getStackTrace(e));
            log.error("SQL 分析失败（StateGraph）: index={}, errorType={}, error={}",
                    index, errorType, errorMsg, e);
        }
    }

    /**
     * 根据异常确定错误类型
     */
    private String determineErrorType(Exception e) {
        String className = e.getClass().getSimpleName();
        if (e instanceof BusinessException be) {
            BizCode bizCode = be.getBizCode();
            if (bizCode != null) {
                return switch (bizCode.name()) {
                    case "AI_CALL_FAILED", "AI_TIMEOUT" -> "AI_TIMEOUT";
                    case "AI_RESPONSE_PARSE_ERROR" -> "AI_PARSE_ERROR";
                    case "SQL_EMPTY" -> "SQL_EMPTY";
                    default -> "GRAPH_ERROR";
                };
            }
        }
        if (className.contains("Timeout") || className.contains("TimeoutException")) {
            return "AI_TIMEOUT";
        }
        return "GRAPH_ERROR";
    }

    /**
     * 重试单个错误日志记录
     *
     * @param errorLogId 错误日志 ID
     * @return 重试结果
     */
    public String retryErrorLog(Long errorLogId) {
        AnalysisErrorLogEntity errorLog = errorLogService.findById(errorLogId)
                .orElseThrow(() -> new BusinessException(BizCode.ERROR_LOG_NOT_FOUND));

        if ("RESOLVED".equals(errorLog.getRetryStatus())) {
            return "该错误已解决，无需重试";
        }

        // 标记为重试中
        errorLogService.markRetrying(errorLogId);

        // 提交到线程池异步重试（使用 Graph 执行）
        CompletableFuture.runAsync(() -> {
            try {
                // 创建临时任务
                var task = taskService.createTask("重试-" + errorLog.getId());
                String retryTaskId = task.getTaskId();

                Map<String, Object> input = LineageStateGraph.buildInput(
                        retryTaskId, errorLog.getSqlText(), 0);
                lineageStateGraph.compile().invoke(input);

                errorLogService.markResolved(errorLogId);
                log.info("重试成功: errorLogId={}", errorLogId);
            } catch (Exception e) {
                log.warn("重试失败: errorLogId={}", errorLogId, e);
                int newRetryCount = errorLog.getRetryCount() + 1;
                if (newRetryCount >= errorLog.getMaxRetry()) {
                    errorLogService.markAbandoned(errorLogId);
                }
            }
        }, sqlAnalysisExecutor);

        return "已提交重试，结果稍后更新";
    }

    /**
     * 重试整个任务中所有待重试的错误
     */
    public String retryTaskErrors(String taskId) {
        List<AnalysisErrorLogEntity> pendingErrors = errorLogService.findPendingRetry(taskId);
        if (pendingErrors.isEmpty()) {
            return "没有待重试的错误";
        }

        for (AnalysisErrorLogEntity error : pendingErrors) {
            retryErrorLog(error.getId());
        }

        return "已提交 " + pendingErrors.size() + " 个重试任务";
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }

    private String getStackTrace(Exception e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        e.printStackTrace(pw);
        String stack = sw.toString();
        return stack.length() > 2000 ? stack.substring(0, 2000) : stack;
    }
}
