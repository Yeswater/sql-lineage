package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 实时血缘流图中的字段关系 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeGraphRelationVO {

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
}
