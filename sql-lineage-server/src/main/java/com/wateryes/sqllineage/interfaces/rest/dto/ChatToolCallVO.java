package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat Tool 调用记录 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatToolCallVO {

    /** 工具方法名 */
    private String toolName;

    /** 工具展示名 */
    private String toolLabel;

    /** 参数摘要 */
    private String parametersSummary;

    /** 结果摘要（截断） */
    private String resultSummary;

    /** 前端跳转路径（可选） */
    private String linkPath;
}
