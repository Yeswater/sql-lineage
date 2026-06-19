package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 线程池摘要 VO（供状态栏与运维中心使用）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThreadPoolSummaryVO {

    /** 线程池名称 */
    private String name;

    /** 活跃线程数 */
    private int active;

    /** 最大线程数 */
    private int max;

    /** 队列当前长度 */
    private int queueSize;

    /** 队列容量 */
    private int queueCapacity;

    /** 已完成任务数 */
    private long completed;

    /** 利用率（百分比） */
    private int utilization;
}
