package com.wateryes.sqllineage.infrastructure.ai.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 自动修复建议日志实体
 *
 * @author wateryes
 */
@TableName("ai_auto_fix_log")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutoFixLogEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("conflict_analysis_id")
    private Long conflictAnalysisId;

    @TableField("root_cause")
    private String rootCause;

    @TableField("proposed_fix_json")
    private String proposedFixJson;

    private BigDecimal confidence;

    @TableField("fix_action")
    private String fixAction;

    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
