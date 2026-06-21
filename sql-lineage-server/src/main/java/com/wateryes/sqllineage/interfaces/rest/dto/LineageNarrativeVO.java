package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 血缘叙事响应 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LineageNarrativeVO {

    /** 报告标题 */
    private String title;

    /** 叙事段落 */
    private List<String> paragraphs;

    /** 高亮节点表名 */
    private List<String> highlightNodes;

    /** 是否因规模截断 */
    private Boolean truncated;

    /** 截断提示 */
    private String truncateHint;
}
