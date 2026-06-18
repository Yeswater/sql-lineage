package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 血缘字段关系实体
 */
@TableName("lineage_relation")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LineageRelationEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属分析记录 ID */
    @TableField("analysis_id")
    private Long analysisId;

    /** 源表名 */
    @TableField("source_table")
    private String sourceTable;

    /** 源列名 */
    @TableField("source_column")
    private String sourceColumn;

    /** 目标表名 */
    @TableField("target_table")
    private String targetTable;

    /** 目标列名 */
    @TableField("target_column")
    private String targetColumn;

    /** 关系类型：select/join/where/insert/update/delete/expression */
    @TableField("relation_type")
    private String relationType;

    /** 置信度 */
    private String confidence;

    /** 解析来源: parser / ai / hybrid */
    @TableField("parse_source")
    private String parseSource;

    /** 转换表达式详情 */
    @TableField("expression_detail")
    private String expressionDetail;

    /** 子类型: direct/expression/aggregate/window/case_when/udf */
    @TableField("relation_sub_type")
    private String relationSubType;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
