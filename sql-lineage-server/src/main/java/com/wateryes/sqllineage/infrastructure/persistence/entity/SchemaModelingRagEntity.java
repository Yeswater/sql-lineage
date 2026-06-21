package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Schema 建模 RAG 案例实体——记录用户确认/忽略/修正的建模结果
 */
@TableName("schema_modeling_rag")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SchemaModelingRagEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 来源分析记录 ID */
    @TableField("analysis_id")
    private Long analysisId;

    /** 建模目标表名 */
    @TableField("table_name")
    private String tableName;

    /** SQL 文本 MD5 指纹 */
    @TableField("sql_md5")
    private String sqlMd5;

    /** 最终或建议的 schema JSON */
    @TableField("schema_json")
    private String schemaJson;

    /** 结果：CONFIRMED / IGNORED / CORRECTED */
    private String outcome;

    /** SQL 涉及表名 JSON 数组 */
    @TableField("source_tables")
    private String sourceTables;

    /** 创建时间 */
    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    /** 最后更新时间 */
    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
