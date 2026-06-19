package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 全局搜索——分析记录结果项
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalysisSearchItemVO {

    /** 分析记录 ID */
    private Long id;

    /** SQL 摘要（截断） */
    private String sql;

    /** 涉及表数量 */
    private int tableCount;

    /** 分析时间 */
    private LocalDateTime createdAt;
}
