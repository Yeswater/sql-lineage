package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI 质量看板指标 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiQualityMetricsVO {

    /** 分析记录总数 */
    private int totalAnalyses;

    /** CONFLICT 记录数 */
    private long conflictCount;

    /** CONFLICT 率（0～1） */
    private double conflictRate;

    /** HYBRID 记录数 */
    private long hybridCount;

    /** HYBRID 率（0～1） */
    private double hybridRate;

    /** 失败记录数 */
    private long failureCount;

    /** 失败率（0～1） */
    private double failureRate;

    /** 待审冲突数 */
    private long pendingConflictReviews;

    /** 已采纳修复数 */
    private long fixAppliedCount;

    /** 已拒绝修复数 */
    private long fixRejectedCount;

    /** 人工采纳率（APPLIED / (APPLIED+REJECTED)） */
    private double adoptionRate;

    /** 今日 AI 调用次数（ai_analyze 节点） */
    private long todayAiCallCount;

    /** AI 平均延迟（毫秒） */
    private double avgAiLatencyMs;

    /** AI P95 延迟（毫秒） */
    private long p95AiLatencyMs;
}
