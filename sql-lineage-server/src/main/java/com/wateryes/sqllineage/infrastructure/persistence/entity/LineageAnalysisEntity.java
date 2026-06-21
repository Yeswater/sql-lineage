package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 血缘分析记录实体
 */
@TableName("lineage_analysis")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LineageAnalysisEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 原始 SQL 语句 */
    @TableField("original_sql")
    private String originalSql;

    /** 血缘分析摘要 */
    private String summary;

    /** AI 原始响应 JSON */
    @TableField("raw_response")
    private String rawResponse;

    /** SQL 类型：DDL / DML / DQL */
    @TableField("sql_type")
    private String sqlType;

    /** 规范化 SQL 的 MD5 值（用于数据库层面去重） */
    @TableField("sql_md5")
    private String sqlMd5;

    /** 所属批处理任务 ID */
    @TableField("task_id")
    private String taskId;

    /** 流程状态：PENDING / RUNNING / COMPLETED / FAILED */
    @TableField("flow_state")
    private String flowState;

    /** 分析模式: AI_ONLY / PARSER_ONLY / HYBRID */
    @TableField("analyze_mode")
    private String analyzeMode;

    /** 整体置信度 */
    private String confidence;

    /** 最终解析来源: parser / ai / hybrid */
    @TableField("parse_source")
    private String parseSource;

    /** 关联数据源 ID */
    @TableField("datasource_id")
    private Long datasourceId;

    /** 创建人用户 ID */
    @TableField("create_by")
    private Long createBy;

    /** 所属部门 ID */
    @TableField("dept_id")
    private Long deptId;

    /** 传统解析器原始输出（审计用） */
    @TableField("parser_raw_json")
    private String parserRawJson;

    /** AI 原始响应（审计用） */
    @TableField("ai_raw_response")
    private String aiRawResponse;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
