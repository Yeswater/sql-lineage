package com.wateryes.sqllineage.infrastructure.ai.persistence.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * AI 模型场景绑定实体——对应 lineage.ai_model_scenario
 */
@TableName("ai_model_scenario")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiModelScenarioEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 场景：ANALYZE/CHAT/SCHEMA_SUGGEST/AUTO_FIX */
    private String scenario;

    /** 模型 ID */
    @TableField("model_id")
    private Long modelId;

    /** 优先级，越小越优先 */
    private Integer priority;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
