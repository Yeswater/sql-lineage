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

    /** AI API 最大并发数（默认 1，通过 Semaphore 控制） */
    private static final int DEFAULT_MAX_CONCURRENT_AI_CALLS = 1;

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
     */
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
}
