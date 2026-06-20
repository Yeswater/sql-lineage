package com.wateryes.sqllineage.infrastructure.mq;

import com.wateryes.sqllineage.application.lineage.AnalysisErrorLogService;
import com.wateryes.sqllineage.application.lineage.AnalysisTaskService;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageMqConsumeLogEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MQ 超时重发调度器——扫描 PROCESSING 超过阈值的台账并重投消息
 */
@Component
public class LineageMqTimeoutResendScheduler {

    private static final Logger log = LoggerFactory.getLogger(LineageMqTimeoutResendScheduler.class);

    private final LineageMqConsumeService consumeService;

    private final LineageMessageProducer messageProducer;

    private final AnalysisTaskService taskService;

    private final AnalysisErrorLogService errorLogService;

    public LineageMqTimeoutResendScheduler(LineageMqConsumeService consumeService,
                                         LineageMessageProducer messageProducer,
                                         AnalysisTaskService taskService,
                                         AnalysisErrorLogService errorLogService) {
        this.consumeService = consumeService;
        this.messageProducer = messageProducer;
        this.taskService = taskService;
        this.errorLogService = errorLogService;
    }

    /**
     * 每分钟扫描一次超时消费记录
     */
    @Scheduled(fixedDelayString = "${sqllineage.mq.timeout-scan-interval-ms:60000}")
    public void resendTimedOutMessages() {
        LocalDateTime deadline = java.time.LocalDateTime.now().minusMinutes(consumeService.getTimeoutMinutes());
        for (LineageMqConsumeLogEntity stale : consumeService.listStaleForResend()) {
            if (stale.getSqlText() == null || stale.getSqlText().isBlank()) {
                log.warn("超时记录缺少 SQL 文本，标记失败: taskId={}, sqlIndex={}",
                        stale.getTaskId(), stale.getSqlIndex());
                consumeService.markAbandonedAfterMaxRetry(stale.getId());
                markTaskFailedOnce(stale);
                continue;
            }

            if (stale.getRetryCount() != null && stale.getRetryCount() >= consumeService.getMaxRetryCount()) {
                log.warn("MQ 消费已达最大重试次数，放弃: taskId={}, sqlIndex={}",
                        stale.getTaskId(), stale.getSqlIndex());
                consumeService.markAbandonedAfterMaxRetry(stale.getId());
                markTaskFailedOnce(stale);
                continue;
            }

            int reclaimed = consumeService.reclaimForResend(stale.getId(), deadline);
            if (reclaimed <= 0) {
                continue;
            }

            SqlAnalysisMessage message = SqlAnalysisMessage.builder()
                    .taskId(stale.getTaskId())
                    .sqlIndex(stale.getSqlIndex())
                    .sqlText(stale.getSqlText())
                    .enableAi(stale.getEnableAi())
                    .build();
            messageProducer.sendSqlAnalysis(message);
            log.info("已重发超时 MQ 消息: taskId={}, sqlIndex={}, retryCount={}",
                    stale.getTaskId(), stale.getSqlIndex(), stale.getRetryCount() + 1);
        }
    }

    private void markTaskFailedOnce(LineageMqConsumeLogEntity stale) {
        taskService.incrementCounts(stale.getTaskId(), 0, 0, 1, 0);
        errorLogService.recordError(
                stale.getTaskId(),
                stale.getSqlText(),
                null,
                "MQ_TIMEOUT",
                "SQL 分析超过 " + consumeService.getTimeoutMinutes() + " 分钟未完成，已达最大重试次数",
                null);
    }
}
