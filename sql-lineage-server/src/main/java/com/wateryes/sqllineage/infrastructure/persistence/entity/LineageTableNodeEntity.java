package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 血缘表节点实体
 */
@TableName("lineage_table_node")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LineageTableNodeEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属分析记录 ID */
    @TableField("analysis_id")
    private Long analysisId;

    /** 表名 */
    @TableField("table_name")
    private String tableName;

    /** 别名 */
    private String alias;

    /** 节点类型：source / target */
    @TableField("node_type")
    private String nodeType;

    /** 列定义（逗号分隔的列名或 JSON） */
    private String columns;

    /** 产生该节点的 SQL 语句序号（0-based） */
    @TableField("statement_index")
    private Integer statementIndex;

    /** 所属 SQL 语句全文或片段 */
    @TableField("source_sql_snippet")
    private String sourceSqlSnippet;

    /** 关键字在 original_sql 中的起始字符偏移（闭区间） */
    @TableField("sql_offset_start")
    private Integer sqlOffsetStart;

    /** 关键字在 original_sql 中的结束字符偏移（开区间） */
    @TableField("sql_offset_end")
    private Integer sqlOffsetEnd;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
