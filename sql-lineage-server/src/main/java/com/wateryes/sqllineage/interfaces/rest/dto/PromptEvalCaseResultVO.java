package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 单条评测用例结果 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromptEvalCaseResultVO {

    /** 用例 ID */
    private Long caseId;

    /** 用例名称 */
    private String caseName;

    /** 是否通过 */
    private Boolean passed;

    /** 实际输出摘要 */
    private String outputPreview;

    /** 失败原因 */
    private String failReason;

    /** 单条耗时毫秒 */
    private Long durationMs;
}
