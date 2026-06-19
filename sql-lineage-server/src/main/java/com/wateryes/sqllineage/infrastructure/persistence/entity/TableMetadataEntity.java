package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 表元数据实体——从数据源同步的表/视图结构定义
 * <p>
 * 对应 lineage.table_metadata 表，用于元数据定时同步场景。
 * 包含 DDL 文本和 SQL 哈希，支持表结构变更检测。
 *
 * @author wateryes
 */
@TableName("table_metadata")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TableMetadataEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联数据源 ID */
    @TableField("datasource_id")
    private Long datasourceId;

    /** Schema 名 */
    @TableField("schema_name")
    private String schemaName;

    /** 表名 */
    @TableField("table_name")
    private String tableName;

    /** 表类型：TABLE=普通表, VIEW=视图, MATERIALIZED_VIEW=物化视图, FOREIGN=外表 */
    @TableField("table_type")
    private String tableType;

    /** 列定义 JSON */
    @TableField("columns_json")
    private String columnsJson;

    /** 主键列名 JSON */
    @TableField("primary_keys")
    private String primaryKeys;

    /** 外键 JSON */
    @TableField("foreign_keys")
    private String foreignKeys;

    /** 索引信息 JSON */
    @TableField("index_info")
    private String indexInfo;

    /** 表注释 */
    @TableField("table_comment")
    private String tableComment;

    /** 原始 DDL 语句 */
    @TableField("ddl_text")
    private String ddlText;

    /** DDL 内容的 SHA256 哈希值 */
    @TableField("sql_hash")
    private String sqlHash;

    /** 同步状态：SYNCED=已同步, PENDING=待同步, ERROR=同步失败, DEPRECATED=已废弃 */
    @TableField("sync_status")
    private String syncStatus;

    /** 同步错误信息 */
    @TableField("sync_error")
    private String syncError;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
