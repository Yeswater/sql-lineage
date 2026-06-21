package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LineageTableNode {

    private String tableName;

    private String alias;

    private String type;

    private List<String> columns;

    /** 产生该节点的 SQL 语句序号（0-based） */
    private Integer statementIndex;

    /** 所属 SQL 语句片段 */
    private String sourceSqlSnippet;

    /** 关键字在 original_sql 中的起始偏移（闭区间） */
    private Integer sqlOffsetStart;

    /** 关键字在 original_sql 中的结束偏移（开区间） */
    private Integer sqlOffsetEnd;
}
