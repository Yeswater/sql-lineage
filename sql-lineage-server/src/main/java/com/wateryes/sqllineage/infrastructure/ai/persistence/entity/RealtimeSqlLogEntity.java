package com.wateryes.sqllineage.infrastructure.ai.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 实时 SQL 流日志实体
 *
 * @author wateryes
 */
@TableName("realtime_sql_log")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RealtimeSqlLogEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String source;

    @TableField("sql_text")
    private String sqlText;

    private String dialect;

    @TableField("latency_ms")
    private Integer latencyMs;

    @TableField("capture_time")
    private LocalDateTime captureTime;

    @TableField("analysis_id")
    private Long analysisId;

    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;
}
