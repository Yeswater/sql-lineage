package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.interfaces.rest.dto.ThreadPoolStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 线程池监控服务
 * <p>
 * 提供后端线程池运行状态查看能力，供前端监控页面使用。
 *
 * @author wateryes
 */
@Service
public class ThreadPoolMonitorService {

    @Autowired
    @Qualifier("sqlAnalysisExecutor")
    private ThreadPoolTaskExecutor sqlAnalysisExecutor;

    @Autowired
    @Qualifier("aiCallExecutor")
    private ThreadPoolTaskExecutor aiCallExecutor;

    /**
     * 获取所有托管线程池的状态
     */
    public List<ThreadPoolStatus> getAllPoolStatus() {
        List<ThreadPoolStatus> statuses = new ArrayList<>();
        statuses.add(buildStatus("sql-analysis-executor", sqlAnalysisExecutor));
        statuses.add(buildStatus("ai-call-executor", aiCallExecutor));
        return statuses;
    }

    /**
     * 获取指定线程池状态
     */
    public ThreadPoolStatus getPoolStatus(String poolName) {
        ThreadPoolTaskExecutor executor = switch (poolName) {
            case "sql-analysis-executor" -> sqlAnalysisExecutor;
            case "ai-call-executor" -> aiCallExecutor;
            default -> throw new IllegalArgumentException("未知线程池: " + poolName);
        };
        return buildStatus(poolName, executor);
    }

    private ThreadPoolStatus buildStatus(String poolName, ThreadPoolTaskExecutor executor) {
        ThreadPoolStatus status = new ThreadPoolStatus();
        status.setPoolName(poolName);
        status.setActiveCount(executor.getActiveCount());
        status.setCorePoolSize(executor.getCorePoolSize());
        status.setMaximumPoolSize(executor.getMaxPoolSize());
        status.setQueueSize(executor.getThreadPoolExecutor().getQueue().size());
        status.setQueueRemainingCapacity(executor.getThreadPoolExecutor().getQueue().remainingCapacity());
        status.setCompletedTaskCount(executor.getThreadPoolExecutor().getCompletedTaskCount());
        status.setTaskCount(executor.getThreadPoolExecutor().getTaskCount());
        status.setLargestPoolSize(executor.getThreadPoolExecutor().getLargestPoolSize());
        status.setTerminated(executor.getThreadPoolExecutor().isTerminated());
        return status;
    }
}
