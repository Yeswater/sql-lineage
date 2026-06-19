package com.wateryes.sqllineage.infrastructure.mq;

import com.alibaba.cloud.ai.graph.StateGraph;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.AnalysisErrorLogService;
import com.wateryes.sqllineage.application.lineage.AnalysisTaskService;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Map;
import java.util.concurrent.CompletionException;

/**
 * SQL 分析消息消费者——异步执行血缘分析
 * <p>
 * 从 RocketMQ 接收 SQL 分析消息，提交到可动态调整的线程池执行。
 * 消费端立即返回 ACK 消息，实际处理在线程池中异步完成。
 * <p>
 * 线程池并发量可通过前端线程池监控页面动态调整。
 *
 * @author wateryes
 */
@Component
@RocketMQMessageListener(
        topic = LineageMessageProducer.TOPIC_SQL_ANALYSIS,
        consumerGroup = "sql-lineage-consumer-group",
        consumeMode = ConsumeMode.CONCURRENTLY,
        messageModel = MessageModel.CLUSTERING
)
public class LineageMessageConsumer implements RocketMQListener<MessageExt> {

    private static final Logger log = LoggerFactory.getLogger(LineageMessageConsumer.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    @Qualifier("lineageMqExecutor")
    private ThreadPoolTaskExecutor lineageMqExecutor;

    @Autowired
    @Qualifier("lineageGraph")
    private StateGraph lineageStateGraph;

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private AnalysisErrorLogService errorLogService;

    @Override
    public void onMessage(MessageExt messageExt) {
        try {
            String body = new String(messageExt.getBody());
            SqlAnalysisMessage msg = objectMapper.readValue(body, SqlAnalysisMessage.class);

            log.info("收到 SQL 分析消息: taskId={}, sqlIndex={}", msg.getTaskId(), msg.getSqlIndex());

            // 提交到 MQ 专用线程池执行，本方法立即返回（ACK 消息）
            // 队列满时丢弃任务并记录告警日志，不阻塞 MQ 消费线程
            lineageMqExecutor.submit(() -> processSingleSql(msg));

        } catch (Exception e) {
            log.error("MQ 消息解析失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 处理单条 SQL 的血缘分析
     */
    private void processSingleSql(SqlAnalysisMessage msg) {
        String taskId = msg.getTaskId();
        String sqlText = msg.getSqlText();
        int sqlIndex = msg.getSqlIndex();

        try {
            Map<String, Object> input = LineageStateGraph.buildInput(taskId, sqlText, sqlIndex);
            lineageStateGraph.compile().invoke(input);

            taskService.incrementCounts(taskId, 1, 1, 0, 0);
            log.info("MQ SQL 分析成功: taskId={}, sqlIndex={}", taskId, sqlIndex);

        } catch (Exception e) {
            // 从异常链中提取根因 BusinessException，获取精确的错误类型
            String errorType = determineErrorType(e);
            // 提取最内层的业务错误消息（去掉外层 ExecutionException/CompletionException 包装）
            String errorMsg = extractRootCauseMessage(e);

            taskService.incrementCounts(taskId, 1, 0, 1, 0);
            errorLogService.recordError(taskId, sqlText, null,
                    errorType, errorMsg, getStackTrace(e));
            log.error("MQ SQL 分析失败: taskId={}, sqlIndex={}, errorType={}, error={}",
                    taskId, sqlIndex, errorType, errorMsg);
        }
    }

    /**
     * 确定错误类型：从异常链中提取 {@link BusinessException} 的 {@link BizCode}
     */
    private String determineErrorType(Exception e) {
        Throwable cause = e;
        if (e instanceof CompletionException || e instanceof java.util.concurrent.ExecutionException) {
            cause = e.getCause();
        }
        // 处理嵌套的 CompletionException → ExecutionException → BusinessException
        while (cause instanceof CompletionException || cause instanceof java.util.concurrent.ExecutionException) {
            cause = cause.getCause();
        }
        if (cause instanceof BusinessException be) {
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
        if (cause != null) {
            String cn = cause.getClass().getSimpleName();
            if (cn.contains("Timeout") || cn.contains("TimeoutException")) {
                return "AI_TIMEOUT";
            }
        }
        return "GRAPH_ERROR";
    }

    /**
     * 提取最内层的根因错误消息（去除外层异常链包装）
     */
    private String extractRootCauseMessage(Exception e) {
        Throwable cause = e;
        while ((cause instanceof CompletionException
                || cause instanceof java.util.concurrent.ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return msg != null ? msg : "未知错误";
    }

    private String getStackTrace(Exception e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        e.printStackTrace(pw);
        String stack = sw.toString();
        return stack.length() > 2000 ? stack.substring(0, 2000) : stack;
    }
}
