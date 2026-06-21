package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Data;

/**
 * 冲突审核对比——单条字段血缘关系
 */
@Data
public class ConflictReviewRelationVO {

    /** 源表 */
    private String sourceTable;

    /** 源列 */
    private String sourceColumn;

    /** 目标表 */
    private String targetTable;

    /** 目标列 */
    private String targetColumn;

    /** 关系类型 */
    private String relationType;

    /** 置信度 */
    private String confidence;

    /** 解析来源 */
    private String parseSource;

    /** 置信依据说明 */
    private String explainSummary;
}
