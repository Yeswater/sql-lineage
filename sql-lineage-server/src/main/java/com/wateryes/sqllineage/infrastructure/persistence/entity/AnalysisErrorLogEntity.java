package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 错误日志实体
 */
@TableName("analysis_error_log")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisErrorLogEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属任务 ID */
    @TableField("task_id")
    private String taskId;

    /** 原始 SQL 文本 */
    @TableField("sql_text")
    private String sqlText;

    /** 规范化 SQL MD5 */
    @TableField("sql_md5")
    private String sqlMd5;

    /** 错误类型：AI_TIMEOUT / AI_PARSE_ERROR / SQL_EMPTY / DB_ERROR / UNKNOWN */
    @TableField("error_type")
    private String errorType;

    /** 详细错误信息 */
    @TableField("error_message")
    private String errorMessage;

    /** 异常堆栈（可选，调试用） */
    @TableField("stack_trace")
    private String stackTrace;

    /** 已重试次数 */
    @TableField("retry_count")
    private Integer retryCount;

    /** 最大重试次数 */
    @TableField("max_retry")
    private Integer maxRetry;

    /** 重试状态：PENDING / RETRYING / RESOLVED / ABANDONED */
    @TableField("retry_status")
    private String retryStatus;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
