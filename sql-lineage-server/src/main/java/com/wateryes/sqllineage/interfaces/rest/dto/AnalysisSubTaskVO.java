package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 分析子任务 VO——批次任务下的单条 SQL
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisSubTaskVO {

    /** 分析记录 ID */
    private Long analysisId;

    /** 所属批次任务 ID */
    private String batchTaskId;

    /** 子任务 flow 标识（taskId#index） */
    private String subTaskId;

    /** SQL 序号（批次内从 0 起） */
    private Integer sqlIndex;

    /** SQL 预览 */
    private String sqlPreview;

    /** 置信度 */
    private String confidence;

    /** 子任务状态：COMPLETED / SKIPPED / FAILED */
    private String status;

    /** 流程节点数量 */
    private Integer flowNodeCount;

    /** 失败时的错误摘要（与 SQL 预览分离展示） */
    private String errorMessage;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
