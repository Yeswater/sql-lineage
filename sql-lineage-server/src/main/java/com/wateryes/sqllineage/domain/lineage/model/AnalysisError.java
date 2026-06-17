package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 分析错误领域模型
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisError {

    /** 错误记录 ID */
    private Long id;

    /** 任务 ID */
    private String taskId;

    /** SQL 原文 */
    private String sqlText;

    /** SQL 的 MD5 摘要 */
    private String sqlMd5;

    /** 错误类型 */
    private String errorType;

    /** 错误消息 */
    private String errorMessage;

    /** 异常堆栈 */
    private String stackTrace;

    /** 已重试次数 */
    private Integer retryCount;

    /** 最大重试次数 */
    private Integer maxRetry;

    /** 重试状态 */
    private String retryStatus;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
