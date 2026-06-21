package com.wateryes.sqllineage.interfaces.rest.dto;

import com.wateryes.sqllineage.domain.ai.model.ImportPreflightIssueLevelEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 导入预检单条问题 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportPreflightIssueVO {

    /** 问题级别 */
    private ImportPreflightIssueLevelEnum level;

    /** 问题描述 */
    private String message;
}
