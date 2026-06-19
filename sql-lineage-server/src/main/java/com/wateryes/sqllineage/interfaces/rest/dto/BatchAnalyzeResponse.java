package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 批量 SQL 血缘分析响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchAnalyzeResponse {

    /** 批处理任务 ID */
    private String taskId;

    /** 提交的 SQL 条数 */
    private int totalCount;

    /** 任务状态 */
    private String status;
}
