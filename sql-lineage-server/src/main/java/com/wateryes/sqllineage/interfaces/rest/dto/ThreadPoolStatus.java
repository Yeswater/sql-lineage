package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 线程池状态 VO
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThreadPoolStatus {

    /** 线程池名称 */
    private String poolName;

    /** 活跃线程数 */
    private int activeCount;

    /** 核心线程数 */
    private int corePoolSize;

    /** 最大线程数 */
    private int maximumPoolSize;

    /** 队列大小 */
    private int queueSize;

    /** 队列剩余容量 */
    private int queueRemainingCapacity;

    /** 已完成任务数 */
    private long completedTaskCount;

    /** 总任务数 */
    private long taskCount;

    /** 历史最大线程数 */
    private int largestPoolSize;

    /** 是否已终止 */
    private boolean isTerminated;
}
