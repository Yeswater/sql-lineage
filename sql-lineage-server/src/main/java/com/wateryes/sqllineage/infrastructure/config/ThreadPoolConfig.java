package com.wateryes.sqllineage.infrastructure.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 线程池配置
 * <p>
 * 用于多线程 SQL 血缘分析执行，避免阻塞 Web 容器线程。
 * 前端可通过监控 API 查看线程池运行状态。
 *
 * @author wateryes
 */
@Slf4j
@Configuration
public class ThreadPoolConfig {

    /** SQL 分析超时（秒），可通过配置文件覆盖 */
    @Getter
    private int analysisTimeoutSeconds = 120;

    /** AI API 最大并发数（默认 3，通过 Semaphore 控制） */
    public static final int DEFAULT_MAX_CONCURRENT_AI_CALLS = 3;

    /**
     * SQL 分析线程池
     * <p>
     * 核心线程数 = CPU 核数，最大线程数 = 2x CPU 核数，
     * 队列容量 = 500，拒绝策略为调用者线程执行（避免任务丢失）。
     */
    @Bean("sqlAnalysisExecutor")
    public ThreadPoolTaskExecutor sqlAnalysisExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(cores);
        executor.setMaxPoolSize(cores * 2);
        executor.setQueueCapacity(500);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("sql-analysis-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();

        log.info("SQL 分析线程池初始化完成：core={}, max={}, queue={}", cores, cores * 2, 500);
        return executor;
    }

    /**
     * AI 调用专用线程池（与 SQL 分析分离，避免互相阻塞）
     * <p>
     * 已废弃，保留 Bean 定义避免其他代码引用时报 NoSuchBeanDefinitionException。
     * 不再注册到监控面板，后续版本清理。
     */
    @Deprecated
    @Bean("aiCallExecutor")
    public ThreadPoolTaskExecutor aiCallExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Math.max(2, cores / 2));
        executor.setMaxPoolSize(cores);
        executor.setQueueCapacity(200);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("ai-call-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();

        log.info("AI 调用线程池初始化完成：core={}, max={}, queue={}", Math.max(2, cores / 2), cores, 200);
        return executor;
    }

    /**
     * AI API 并发限流信号量
     * <p>
     * 控制同时调用 AI API 的最大请求数，防止 API 限流。
     * 默认 3，可通过前端线程池监控页面调整。
     */
    @Bean("aiConcurrencySemaphore")
    public Semaphore aiConcurrencySemaphore() {
        log.info("AI API 并发信号量初始化完成：permits={}", DEFAULT_MAX_CONCURRENT_AI_CALLS);
        return new Semaphore(DEFAULT_MAX_CONCURRENT_AI_CALLS, true);
    }

    /**
     * 批量导入线程池
     * <p>
     * 用于 Excel 批量导入场景，不与 SQL 分析任务争抢资源。
     * 核心线程数 = max(2, CPU/2)，最大线程数 = CPU 核数，
     * 队列容量 = 1000，拒绝时抛出 AbortPolicy 异常，调用方自行重试。
     */
    @Bean("batchImportExecutor")
    public ThreadPoolTaskExecutor batchImportExecutor() {
        int cores = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Math.max(2, cores / 2));
        executor.setMaxPoolSize(cores);
        executor.setQueueCapacity(1000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("batch-import-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();

        log.info("批量导入线程池初始化完成：core={}, max={}, queue={}",
                Math.max(2, cores / 2), cores, 1000);
        return executor;
    }

    /**
     * MQ 消息消费线程池
     * <p>
     * 用于 RocketMQ 消息的异步消费，避免 MQ 消费线程因 CallerRunsPolicy 阻塞。
     * 队列满时丢弃任务并记录告警日志，不阻塞 MQ 消费线程。
     */
    @Bean("lineageMqExecutor")
    public ThreadPoolTaskExecutor lineageMqExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(200);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("lineage-mq-");
        // 拒绝时丢弃并告警，不阻塞 MQ 消费线程
        executor.setRejectedExecutionHandler((r, e) ->
                log.warn("血缘 MQ 任务队列已满，丢弃任务: {}", r.getClass().getSimpleName())
        );
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();

        log.info("MQ 消息消费线程池初始化完成：core=2, max=4, queue=200");
        return executor;
    }
}
