package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * CONFLICT 审核列表项——分析记录 + 最新审核状态
 */
@Data
public class ConflictReviewVO {

    /** 分析记录 ID */
    private Long id;

    /** 原始 SQL */
    private String originalSql;

    /** 分析摘要 */
    private String summary;

    /** 置信度级别 */
    private String confidence;

    /** SQL 类型 */
    private String sqlType;

    /** 任务 ID */
    private String taskId;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 审核状态：PENDING / APPLIED / REJECTED */
    private String fixAction;
}
