package com.wateryes.sqllineage.infrastructure.ai.persistence.entity;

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

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("analysis_id")
    private Long analysisId;

    @TableField("table_name")
    private String tableName;

    @TableField("suggested_schema_json")
    private String suggestedSchemaJson;

    private String status;

    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
