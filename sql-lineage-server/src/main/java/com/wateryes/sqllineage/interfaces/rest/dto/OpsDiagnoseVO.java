package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 运维/流程 AI 诊断结果 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsDiagnoseVO {

    /** 根因猜测 */
    private String rootCauseGuess;

    /** 排查步骤 */
    private List<String> steps;

    /** 关联指标或标签 */
    private List<String> relatedMetrics;
}
