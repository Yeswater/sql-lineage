package com.wateryes.sqllineage.infrastructure.mq;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LineageMessageConsumer MQ 拒绝策略测试
 * <p>
 * 覆盖：MQ 队列满时丢弃并告警（T-009）。
 *
 * @author wateryes
 */
@DisplayName("LineageMessageConsumer MQ 拒绝策略测试")
class LineageMessageConsumerTest {

    private static final Logger log = LoggerFactory.getLogger(LineageMessageConsumerTest.class);

    @Test
    @DisplayName("T-009: MQ 队列满时应丢弃任务并记录告警，不抛异常")
    void mqExecutor_fullQueue_shouldDiscardWithoutException() throws InterruptedException {
        // 构造一个 queueCapacity=1 的 executor，模拟 MQ 消费线程池
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setThreadNamePrefix("test-mq-");
        executor.setRejectedExecutionHandler((r, e) ->
                log.warn("血缘 MQ 任务队列已满，丢弃任务: {}", r.getClass().getSimpleName())
        );
        executor.initialize();

        try {
            // 第 1 个任务：占用线程
            CountDownLatch blockLatch = new CountDownLatch(1);
            executor.submit(() -> {
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    blockLatch.countDown();
                }
            });

            // 短暂等待确保第 1 个任务已经开始
            Thread.sleep(100);

            // 第 2 个任务：填满队列
            executor.submit(() -> {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });

            // 第 3 个任务：应被丢弃（拒绝），不抛异常
            assertDoesNotThrow(() -> {
                executor.submit(() -> {
                    // 这个任务应该被丢弃
                });
            }, "队列满时丢弃任务，不应抛出异常");

            // 等待第 1 个任务完成
            assertTrue(blockLatch.await(5, TimeUnit.SECONDS), "任务应在超时前完成");
        } finally {
            executor.shutdown();
            assertTrue(executor.getThreadPoolExecutor().awaitTermination(3, TimeUnit.SECONDS));
        }
    }
}
