package com.wateryes.sqllineage.ai.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * AI 智能建模建议日志实体
 *
 * @author wateryes
 */
@TableName("ai_suggestion_log")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiSuggestionLogEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联分析记录 ID */
    @TableField("analysis_id")
    private Long analysisId;

    /** AI 发现的未知表名 */
    @TableField("table_name")
    private String tableName;

    /** AI 建议的完整 schema（JSON 格式） */
    @TableField("suggested_schema_json")
    private String suggestedSchemaJson;

    /** 建议状态：PENDING / CONFIRMED / IGNORED */
    private String status;

    /** 创建时间 */
    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    /** 更新时间 */
    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
