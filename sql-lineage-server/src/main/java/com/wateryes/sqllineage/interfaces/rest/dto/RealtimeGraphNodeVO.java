package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 实时血缘流图中的表节点 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeGraphNodeVO {

    /** 表名 */
    private String tableName;

    /** 别名 */
    private String alias;

    /** 节点类型：source / target */
    private String nodeType;

    /** 列名（逗号分隔） */
    private String columns;
}
