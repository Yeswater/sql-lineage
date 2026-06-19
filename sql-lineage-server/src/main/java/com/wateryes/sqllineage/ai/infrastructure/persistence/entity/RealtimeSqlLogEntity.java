package com.wateryes.sqllineage.ai.infrastructure.persistence.entity;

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

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 来源标识 */
    private String source;

    /** 捕获的原始 SQL */
    @TableField("sql_text")
    private String sqlText;

    /** SQL 方言 */
    private String dialect;

    /** 端到端延迟（毫秒） */
    @TableField("latency_ms")
    private Integer latencyMs;

    /** SQL 被捕获的时间 */
    @TableField("capture_time")
    private LocalDateTime captureTime;

    /** 关联分析记录 ID */
    @TableField("analysis_id")
    private Long analysisId;

    /** 创建时间 */
    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;
}
