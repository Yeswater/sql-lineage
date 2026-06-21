package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Prompt 评测运行记录 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PromptEvalRunVO {

    /** 运行 ID */
    private Long id;

    /** Prompt 配置键 */
    private String promptKey;

    /** 通过数 */
    private Integer passedCount;

    /** 总数 */
    private Integer totalCount;

    /** 耗时毫秒 */
    private Long durationMs;

    /** 模型标识 */
    private String modelLabel;

    /** 用例明细 */
    private List<PromptEvalCaseResultVO> caseResults;

    /** 触发人 */
    private String triggeredBy;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
