package com.wateryes.sqllineage.interfaces.rest.dto;

import com.wateryes.sqllineage.domain.ai.model.ImportPreflightIssueLevelEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 导入预检响应 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportPreflightVO {

    /** 方言猜测 */
    private String dialectGuess;

    /** 预估语句数 */
    private Integer estimatedStatements;

    /** 建议说明 */
    private String recommendation;

    /** 问题列表 */
    private List<ImportPreflightIssueVO> issues;
}
