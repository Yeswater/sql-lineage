package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 基线元数据实体——存储从数据库导入的存量表/视图定义
 * <p>
 * 作为 AI 血缘分析的上下文，让 AI 能够精确推导字段级依赖。
 * 与 LineageTableNodeEntity（分析结果）物理分离，职责清晰。
 *
 * @author wateryes
 */
@TableName("ingested_table")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IngestedTableEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 表名 */
    @TableField("table_name")
    private String tableName;

    /** 别名 */
    private String alias;

    /** 表类型：TABLE / VIEW / MATERIALIZED_VIEW */
    @TableField("table_type")
    @Builder.Default
    private String tableType = "TABLE";

    /** 列定义 JSON：[{"name":"a","type":"int","comment":"..."}] */
    private String columns;

    /** 来源描述：手动导入 / 数据库连接 */
    private String source;

    /** 模式名（如 public、dbo） */
    @TableField("schema_name")
    private String schemaName;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
