package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Data;

import java.util.List;

/**
 * 批量 SQL 血缘分析请求体
 */
@Data
public class BatchAnalyzeRequest {

    /** SQL 文本列表 */
    private List<String> sqlTexts;

    /** 任务名称（可选） */
    private String taskName;

    /** 是否启用 AI 分析（可选，默认 true） */
    private Boolean enableAi;
}
