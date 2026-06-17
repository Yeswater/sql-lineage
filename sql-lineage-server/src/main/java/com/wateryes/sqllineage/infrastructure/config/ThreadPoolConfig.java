package com.wateryes.sqllineage.infrastructure.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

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
     * SQL 分析线程池运行状态
     */
    public ThreadPoolStatus getSqlAnalysisPoolStatus(
            @Qualifier("sqlAnalysisExecutor") ThreadPoolTaskExecutor executor) {
        return buildStatus(executor);
    }

    /**
     * AI 调用线程池运行状态
     */
    public ThreadPoolStatus getAiCallPoolStatus(
            @Qualifier("aiCallExecutor") ThreadPoolTaskExecutor executor) {
        return buildStatus(executor);
    }

    /**
     * 构建线程池状态快照
     */
    private ThreadPoolStatus buildStatus(ThreadPoolTaskExecutor executor) {
        ThreadPoolExecutor threadPoolExecutor = executor.getThreadPoolExecutor();
        ThreadPoolStatus status = new ThreadPoolStatus();
        status.setPoolName(executor.getThreadNamePrefix());
        status.setCorePoolSize(executor.getCorePoolSize());
        status.setMaxPoolSize(executor.getMaxPoolSize());
        status.setPoolSize(threadPoolExecutor.getPoolSize());
        status.setActiveCount(threadPoolExecutor.getActiveCount());
        status.setQueueSize(threadPoolExecutor.getQueue().size());
        status.setQueueRemainingCapacity(threadPoolExecutor.getQueue().remainingCapacity());
        status.setCompletedTaskCount(threadPoolExecutor.getCompletedTaskCount());
        status.setTaskCount(threadPoolExecutor.getTaskCount());
        status.setLargestPoolSize(threadPoolExecutor.getLargestPoolSize());
        return status;
    }

    /**
     * 线程池状态快照
     */
    @Getter
    public static class ThreadPoolStatus {
        private String poolName;
        private int corePoolSize;
        private int maxPoolSize;
        private int poolSize;
        private int activeCount;
        private int queueSize;
        private int queueRemainingCapacity;
        private long completedTaskCount;
        private long taskCount;
        private int largestPoolSize;

        public void setPoolName(String poolName) { this.poolName = poolName; }
        public void setCorePoolSize(int corePoolSize) { this.corePoolSize = corePoolSize; }
        public void setMaxPoolSize(int maxPoolSize) { this.maxPoolSize = maxPoolSize; }
        public void setPoolSize(int poolSize) { this.poolSize = poolSize; }
        public void setActiveCount(int activeCount) { this.activeCount = activeCount; }
        public void setQueueSize(int queueSize) { this.queueSize = queueSize; }
        public void setQueueRemainingCapacity(int queueRemainingCapacity) { this.queueRemainingCapacity = queueRemainingCapacity; }
        public void setCompletedTaskCount(long completedTaskCount) { this.completedTaskCount = completedTaskCount; }
        public void setTaskCount(long taskCount) { this.taskCount = taskCount; }
        public void setLargestPoolSize(int largestPoolSize) { this.largestPoolSize = largestPoolSize; }

        /** 队列使用率（百分比） */
        public double getQueueUsageRate() {
            int total = queueSize + queueRemainingCapacity;
            return total > 0 ? (double) queueSize / total * 100 : 0;
        }

        /** 线程使用率（百分比） */
        public double getThreadUsageRate() {
            return maxPoolSize > 0 ? (double) activeCount / maxPoolSize * 100 : 0;
        }
    }
}
