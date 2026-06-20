package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分析历史列表项——含审核状态与解析来源
 */
@Data
public class LineageAnalysisListVO {

    /** 分析记录 ID */
    private Long id;

    /** 原始 SQL */
    private String originalSql;

    /** 分析摘要 */
    private String summary;

    /** 置信度级别 */
    private String confidence;

    /** 解析来源：parser / ai / hybrid */
    private String parseSource;

    /** SQL 类型 */
    private String sqlType;

    /** 任务 ID */
    private String taskId;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 审核状态：PENDING / APPLIED / REJECTED，非冲突记录为空 */
    private String fixAction;

    /** 是否必须先完成审核才能查看血缘（CONFLICT 且待审） */
    private Boolean reviewRequired;

    /** 冲突摘要（列表展示） */
    private String conflictSummary;

    /** 冲突条目数量（列表展示） */
    private Integer conflictCount;
}
