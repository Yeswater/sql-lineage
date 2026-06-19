package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.interfaces.rest.dto.ThreadPoolStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;

/**
 * 线程池监控服务
 * <p>
 * 提供后端线程池运行状态查看和动态调整能力。
 * 前端可通过线程池监控页面查看并调整各线程池的并发量。
 *
 * @author wateryes
 */
@Service
public class ThreadPoolMonitorService {

    private static final Logger log = LoggerFactory.getLogger(ThreadPoolMonitorService.class);

    @Autowired
    @Qualifier("sqlAnalysisExecutor")
    private ThreadPoolTaskExecutor sqlAnalysisExecutor;

    @Autowired
    @Qualifier("batchImportExecutor")
    private ThreadPoolTaskExecutor batchImportExecutor;

    @Autowired
    @Qualifier("aiConcurrencySemaphore")
    private Semaphore aiConcurrencySemaphore;

    /** 所有托管线程池的注册表 */
    private final Map<String, ThreadPoolTaskExecutor> registry = new LinkedHashMap<>();

    @Autowired
    public void init() {
        registry.put("sql-analysis-executor", sqlAnalysisExecutor);
        registry.put("batch-import-executor", batchImportExecutor);
        // aiCallExecutor 已废弃，不再注册到监控面板
    }

    /**
     * 获取所有托管线程池的状态
     */
    public List<ThreadPoolStatus> getAllPoolStatus() {
        List<ThreadPoolStatus> statuses = new ArrayList<>();
        for (Map.Entry<String, ThreadPoolTaskExecutor> entry : registry.entrySet()) {
            statuses.add(buildStatus(entry.getKey(), entry.getValue()));
        }
        // 添加 AI 并发信号量状态
        statuses.add(buildSemaphoreStatus());
        return statuses;
    }

    /**
     * 获取指定线程池状态
     */
    public ThreadPoolStatus getPoolStatus(String poolName) {
        if ("ai-concurrency-limiter".equals(poolName)) {
            return buildSemaphoreStatus();
        }
        ThreadPoolTaskExecutor executor = registry.get(poolName);
        if (executor == null) {
            throw new IllegalArgumentException("未知线程池: " + poolName);
        }
        return buildStatus(poolName, executor);
    }

    /**
     * 动态调整线程池大小
     *
     * @param poolName     线程池名称
     * @param corePoolSize 新的核心线程数（>=1）
     * @param maxPoolSize  新的最大线程数（>= corePoolSize）
     */
    public ThreadPoolStatus resizePool(String poolName, int corePoolSize, int maxPoolSize) {
        if ("ai-concurrency-limiter".equals(poolName)) {
            return resizeSemaphore(corePoolSize);
        }
        ThreadPoolTaskExecutor executor = registry.get(poolName);
        if (executor == null) {
            throw new IllegalArgumentException("未知线程池: " + poolName);
        }
        if (corePoolSize < 1) {
            throw new IllegalArgumentException("核心线程数不能小于 1");
        }
        if (maxPoolSize < corePoolSize) {
            maxPoolSize = corePoolSize;
        }

        // 先读取旧值，再更新线程池参数，确保日志能准确对比新旧值
        int oldCore = executor.getCorePoolSize();
        int oldMax = executor.getMaxPoolSize();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);

        log.info("线程池调整: name={}, core={}→{}, max={}→{}",
                poolName, oldCore, corePoolSize, oldMax, maxPoolSize);

        return buildStatus(poolName, executor);
    }

    /**
     * 动态调整 AI 并发信号量的许可数
     *
     * @param permits 新的并发许可数（>=1）
     */
    private ThreadPoolStatus resizeSemaphore(int permits) {
        if (permits < 1) {
            throw new IllegalArgumentException("并发数不能小于 1");
        }

        int currentPermits = aiConcurrencySemaphore.availablePermits();
        if (permits > currentPermits) {
            // 增加许可
            aiConcurrencySemaphore.release(permits - currentPermits);
        } else if (permits < currentPermits) {
            // 减少许可：通过 drain + release 实现重新设置
            aiConcurrencySemaphore.drainPermits();
            aiConcurrencySemaphore.release(permits);
        }

        log.info("AI 并发信号量调整: permits={}→{}", currentPermits, permits);
        return buildSemaphoreStatus();
    }

    /**
     * 构建线程池状态快照
     */
    private ThreadPoolStatus buildStatus(String poolName, ThreadPoolTaskExecutor executor) {
        ThreadPoolStatus status = new ThreadPoolStatus();
        status.setPoolName(poolName);
        status.setActiveCount(executor.getActiveCount());
        status.setCorePoolSize(executor.getCorePoolSize());
        status.setMaximumPoolSize(executor.getMaxPoolSize());
        java.util.concurrent.ThreadPoolExecutor raw = executor.getThreadPoolExecutor();
        status.setQueueSize(raw.getQueue().size());
        status.setQueueRemainingCapacity(raw.getQueue().remainingCapacity());
        status.setCompletedTaskCount(raw.getCompletedTaskCount());
        status.setTaskCount(raw.getTaskCount());
        status.setLargestPoolSize(raw.getLargestPoolSize());
        status.setTerminated(raw.isTerminated());
        return status;
    }

    /**
     * 构建 AI 信号量状态
     */
    private ThreadPoolStatus buildSemaphoreStatus() {
        ThreadPoolStatus status = new ThreadPoolStatus();
        status.setPoolName("ai-concurrency-limiter");
        status.setCorePoolSize(aiConcurrencySemaphore.availablePermits());
        status.setMaximumPoolSize(aiConcurrencySemaphore.availablePermits());
        status.setActiveCount(0); // 信号量不追踪活跃数
        status.setQueueSize(aiConcurrencySemaphore.getQueueLength());
        status.setCompletedTaskCount(0);
        status.setTaskCount(0);
        return status;
    }
}
