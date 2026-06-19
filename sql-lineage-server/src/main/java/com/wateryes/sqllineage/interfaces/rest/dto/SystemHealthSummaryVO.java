package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 系统健康摘要 VO（状态栏轮询）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemHealthSummaryVO {

    private SidecarHealthVO sidecar;
    private McpHealthVO mcp;
    /** RocketMQ 健康状态 */
    private MqHealthVO mq;
    private DbHealthVO db;
    private long pendingReview;
    private long pendingRetry;
    private int queueBacklog;
    private List<ThreadPoolSummaryVO> threadPools;
}
