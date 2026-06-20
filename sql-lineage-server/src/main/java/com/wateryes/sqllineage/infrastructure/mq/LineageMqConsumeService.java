package com.wateryes.sqllineage.infrastructure.mq;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageMqConsumeLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageMqConsumeLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * MQ 消费台账服务——幂等抢占、完成标记、超时扫描
 */
@Service
public class LineageMqConsumeService {

    private static final Logger log = LoggerFactory.getLogger(LineageMqConsumeService.class);

    /** 消费状态：处理中 */
    public static final String STATUS_PROCESSING = "PROCESSING";

    /** 消费状态：已完成 */
    public static final String STATUS_COMPLETED = "COMPLETED";

    /** 消费状态：已失败 */
    public static final String STATUS_FAILED = "FAILED";

    private final LineageMqConsumeLogMapper consumeLogMapper;

    /** 单条 SQL 处理超时（分钟） */
    private final int timeoutMinutes;

    /** 超时后最大重发次数（不含首次消费） */
    private final int maxRetryCount;

    public LineageMqConsumeService(LineageMqConsumeLogMapper consumeLogMapper,
                                   @Value("${sqllineage.mq.consume-timeout-minutes:10}") int timeoutMinutes,
                                   @Value("${sqllineage.mq.max-retry-count:2}") int maxRetryCount) {
        this.consumeLogMapper = consumeLogMapper;
        this.timeoutMinutes = timeoutMinutes;
        this.maxRetryCount = maxRetryCount;
    }

    /**
     * 消费抢占结果
     */
    public enum AcquireResult {
        /** 允许开始处理 */
        PROCEED,
        /** 已成功完成，跳过重复消费 */
        SKIP_COMPLETED,
        /** 仍在处理窗口内，跳过并发重复 */
        SKIP_IN_PROGRESS
    }

    /**
     * 尝试抢占消费权（幂等）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AcquireResult tryAcquire(SqlAnalysisMessage message, String mqMsgId) {
        String taskId = message.getTaskId();
        int sqlIndex = message.getSqlIndex();
        LineageMqConsumeLogEntity existing = consumeLogMapper.selectByTaskAndIndex(taskId, sqlIndex);
        LocalDateTime now = LocalDateTime.now();

        if (existing == null) {
            LineageMqConsumeLogEntity created = LineageMqConsumeLogEntity.builder()
                    .taskId(taskId)
                    .sqlIndex(sqlIndex)
                    .sqlText(message.getSqlText())
                    .enableAi(message.getEnableAi())
                    .consumeStatus(STATUS_PROCESSING)
                    .mqMsgId(mqMsgId)
                    .retryCount(0)
                    .startedAt(now)
                    .build();
            consumeLogMapper.insert(created);
            return AcquireResult.PROCEED;
        }

        if (STATUS_COMPLETED.equals(existing.getConsumeStatus())) {
            log.info("MQ 消息已处理完成，跳过重复消费: taskId={}, sqlIndex={}", taskId, sqlIndex);
            return AcquireResult.SKIP_COMPLETED;
        }

        if (STATUS_PROCESSING.equals(existing.getConsumeStatus())) {
            LocalDateTime deadline = now.minusMinutes(timeoutMinutes);
            if (existing.getStartedAt() != null && existing.getStartedAt().isAfter(deadline)) {
                log.debug("MQ 消息仍在处理中，跳过: taskId={}, sqlIndex={}", taskId, sqlIndex);
                return AcquireResult.SKIP_IN_PROGRESS;
            }
            int reclaimed = consumeLogMapper.reclaimStaleProcessing(existing.getId(), deadline, mqMsgId);
            if (reclaimed > 0) {
                log.warn("MQ 消费超时抢占: taskId={}, sqlIndex={}, retry={}",
                        taskId, sqlIndex, existing.getRetryCount() + 1);
                return AcquireResult.PROCEED;
            }
            return AcquireResult.SKIP_IN_PROGRESS;
        }

        // FAILED 等状态：允许人工/重投消息再次处理
        consumeLogMapper.update(null, new LambdaUpdateWrapper<LineageMqConsumeLogEntity>()
                .eq(LineageMqConsumeLogEntity::getId, existing.getId())
                .set(LineageMqConsumeLogEntity::getConsumeStatus, STATUS_PROCESSING)
                .set(LineageMqConsumeLogEntity::getStartedAt, now)
                .set(LineageMqConsumeLogEntity::getMqMsgId, mqMsgId)
                .set(LineageMqConsumeLogEntity::getSqlText, message.getSqlText())
                .set(LineageMqConsumeLogEntity::getEnableAi, message.getEnableAi())
                .set(LineageMqConsumeLogEntity::getCompletedAt, null));
        return AcquireResult.PROCEED;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCompleted(String taskId, int sqlIndex) {
        consumeLogMapper.update(null, new LambdaUpdateWrapper<LineageMqConsumeLogEntity>()
                .eq(LineageMqConsumeLogEntity::getTaskId, taskId)
                .eq(LineageMqConsumeLogEntity::getSqlIndex, sqlIndex)
                .set(LineageMqConsumeLogEntity::getConsumeStatus, STATUS_COMPLETED)
                .set(LineageMqConsumeLogEntity::getCompletedAt, LocalDateTime.now()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(String taskId, int sqlIndex) {
        consumeLogMapper.update(null, new LambdaUpdateWrapper<LineageMqConsumeLogEntity>()
                .eq(LineageMqConsumeLogEntity::getTaskId, taskId)
                .eq(LineageMqConsumeLogEntity::getSqlIndex, sqlIndex)
                .set(LineageMqConsumeLogEntity::getConsumeStatus, STATUS_FAILED)
                .set(LineageMqConsumeLogEntity::getCompletedAt, LocalDateTime.now()));
    }

    /**
     * 扫描超时 PROCESSING 记录并重发 MQ
     */
    public List<LineageMqConsumeLogEntity> listStaleForResend() {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(timeoutMinutes);
        return consumeLogMapper.selectStaleProcessing(deadline, 50);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markAbandonedAfterMaxRetry(Long id) {
        consumeLogMapper.update(null, new LambdaUpdateWrapper<LineageMqConsumeLogEntity>()
                .eq(LineageMqConsumeLogEntity::getId, id)
                .set(LineageMqConsumeLogEntity::getConsumeStatus, STATUS_FAILED)
                .set(LineageMqConsumeLogEntity::getCompletedAt, LocalDateTime.now()));
    }

    public int getTimeoutMinutes() {
        return timeoutMinutes;
    }

    public int getMaxRetryCount() {
        return maxRetryCount;
    }

    /**
     * 调度器重发前抢占超时记录（更新 started_at 与 retry_count）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int reclaimForResend(Long id, LocalDateTime deadline) {
        return consumeLogMapper.reclaimStaleProcessing(id, deadline, "scheduler-resend");
    }
}
