package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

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

    /** 冲突摘要（列表展示） */
    private String conflictSummary;

    /** 冲突明细（人类可读） */
    private List<String> conflictDetails;

    /** 传统解析器识别的关系数 */
    private Integer parserRelationCount;

    /** AI 识别的关系数 */
    private Integer aiRelationCount;

    /** 解析引擎摘要 */
    private String parserSummary;

    /** AI 分析摘要 */
    private String aiSummary;

    /** 解析引擎字段关系列表 */
    private List<ConflictReviewRelationVO> parserRelations;

    /** AI 分析字段关系列表 */
    private List<ConflictReviewRelationVO> aiRelations;
}
