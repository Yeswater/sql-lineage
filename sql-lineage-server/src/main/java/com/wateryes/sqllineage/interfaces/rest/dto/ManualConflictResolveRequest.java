package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Data;

/**
 * 人工冲突诊断请求
 */
@Data
public class ManualConflictResolveRequest {

    /**
     * 人工裁决：PARSER（采纳解析器）/ AI（采纳 AI）/ REJECT（忽略冲突）
     */
    private String resolution;

    /** 备注说明（可选） */
    private String comment;
}
