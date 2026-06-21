package com.wateryes.sqllineage.interfaces.rest.dto;

import com.wateryes.sqllineage.domain.ai.model.InsightSeverityEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 上下文洞察卡片 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InsightVO {

    /** 严重级别 */
    private InsightSeverityEnum severity;

    /** 标题 */
    private String title;

    /** 详情 */
    private String detail;

    /** 跳转链接 */
    private String actionLink;
}
