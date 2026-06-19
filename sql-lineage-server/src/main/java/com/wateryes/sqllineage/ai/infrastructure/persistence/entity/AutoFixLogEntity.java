package com.wateryes.sqllineage.ai.infrastructure.persistence.entity;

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

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** CONFLICT 状态的分析记录 ID */
    @TableField("conflict_analysis_id")
    private Long conflictAnalysisId;

    /** AI 诊断的根因 */
    @TableField("root_cause")
    private String rootCause;

    /** 建议的修复内容（JSON） */
    @TableField("proposed_fix_json")
    private String proposedFixJson;

    /** 置信度 0-100 */
    private BigDecimal confidence;

    /** 修复动作：PENDING / APPLIED / REJECTED */
    @TableField("fix_action")
    private String fixAction;

    /** 创建时间 */
    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    /** 更新时间 */
    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
