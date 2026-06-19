package com.wateryes.sqllineage.infrastructure.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ThreadPoolConfig 集成测试
 * <p>
 * 覆盖：batchImportExecutor 初始化参数验证（T-002）、
 * lineageMqExecutor 拒绝策略验证（T-009 间接）。
 *
 * @author wateryes
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("ThreadPoolConfig 集成测试")
class ThreadPoolConfigTest {

    @Autowired
    @Qualifier("batchImportExecutor")
    private ThreadPoolTaskExecutor batchImportExecutor;

    @Autowired
    @Qualifier("lineageMqExecutor")
    private ThreadPoolTaskExecutor lineageMqExecutor;

    @Autowired
    @Qualifier("aiConcurrencySemaphore")
    private java.util.concurrent.Semaphore aiConcurrencySemaphore;

    @Test
    @DisplayName("T-002: batchImportExecutor 应正确初始化")
    void batchImportExecutor_shouldBeConfiguredCorrectly() {
        int cores = Runtime.getRuntime().availableProcessors();
        int expectedCore = Math.max(2, cores / 2);

        assertNotNull(batchImportExecutor, "batchImportExecutor bean 应存在");
        assertEquals(expectedCore, batchImportExecutor.getCorePoolSize(),
                "corePoolSize 应为 max(2, CPU/2)");
        assertEquals(cores, batchImportExecutor.getMaxPoolSize(),
                "maxPoolSize 应为 CPU 核数");

        ThreadPoolExecutor raw = batchImportExecutor.getThreadPoolExecutor();
        assertEquals(1000, raw.getQueue().remainingCapacity() + raw.getQueue().size(),
                "queueCapacity 应为 1000");
        assertInstanceOf(ThreadPoolExecutor.AbortPolicy.class, raw.getRejectedExecutionHandler(),
                "RejectedExecutionHandler 应为 AbortPolicy");

        assertEquals("batch-import-", batchImportExecutor.getThreadNamePrefix(),
                "线程名前缀应为 batch-import-");
    }

    @Test
    @DisplayName("lineageMqExecutor 应使用 CallerRunsPolicy 避免任务丢失")
    void lineageMqExecutor_shouldUseCallerRunsPolicy() {
        assertNotNull(lineageMqExecutor, "lineageMqExecutor bean 应存在");
        assertEquals(2, lineageMqExecutor.getCorePoolSize(), "corePoolSize 应为 2");
        assertEquals(8, lineageMqExecutor.getMaxPoolSize(), "maxPoolSize 应为 8");

        ThreadPoolExecutor raw = lineageMqExecutor.getThreadPoolExecutor();
        assertInstanceOf(ThreadPoolExecutor.CallerRunsPolicy.class, raw.getRejectedExecutionHandler(),
                "RejectedExecutionHandler 应为 CallerRunsPolicy");

        assertEquals("lineage-mq-", lineageMqExecutor.getThreadNamePrefix(),
                "线程名前缀应为 lineage-mq-");
    }

    @Test
    @DisplayName("T-004: aiConcurrencySemaphore permits 默认应为 1")
    void aiConcurrencySemaphore_shouldHave1Permits() {
        assertNotNull(aiConcurrencySemaphore, "aiConcurrencySemaphore bean 应存在");
        assertEquals(1, aiConcurrencySemaphore.availablePermits(),
                "默认 permits 应为 1（单 API Key 限流场景）");
    }

    @Test
    @DisplayName("batchImportExecutor 队列满时应抛出 AbortPolicy 异常")
    void batchImportExecutor_fullQueue_shouldThrowAbort() {
        ThreadPoolTaskExecutor smallExecutor = new ThreadPoolTaskExecutor();
        smallExecutor.setCorePoolSize(1);
        smallExecutor.setMaxPoolSize(1);
        smallExecutor.setQueueCapacity(1);
        smallExecutor.setThreadNamePrefix("test-abort-");
        smallExecutor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        smallExecutor.initialize();

        // 提交 2 个任务占满线程和队列
        smallExecutor.submit(() -> {
            try { Thread.sleep(5000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        smallExecutor.submit(() -> {
            try { Thread.sleep(5000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        // 第 3 个任务应触发 AbortPolicy
        assertThrows(RejectedExecutionException.class,
                () -> smallExecutor.submit(() -> {}),
                "队列满时应抛出 RejectedExecutionException");
        smallExecutor.shutdown();
    }

    @Test
    @DisplayName("DEFAULT_MAX_CONCURRENT_AI_CALLS 应为 1")
    void constant_shouldBe1() {
        assertEquals(1, ThreadPoolConfig.DEFAULT_MAX_CONCURRENT_AI_CALLS,
                "DEFAULT_MAX_CONCURRENT_AI_CALLS 应为 1，单 Key 限流场景");
    }
}
