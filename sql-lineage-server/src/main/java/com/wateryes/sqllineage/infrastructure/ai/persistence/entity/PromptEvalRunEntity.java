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
 * Prompt 评测运行记录实体——对应 lineage.prompt_eval_run
 */
@TableName("prompt_eval_run")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromptEvalRunEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 目标 Prompt 配置键 */
    @TableField("prompt_key")
    private String promptKey;

    /** 通过用例数 */
    @TableField("passed_count")
    private Integer passedCount;

    /** 总用例数 */
    @TableField("total_count")
    private Integer totalCount;

    /** 耗时毫秒 */
    @TableField("duration_ms")
    private Long durationMs;

    /** 模型标识 */
    @TableField("model_label")
    private String modelLabel;

    /** 详细结果 JSON */
    @TableField("result_json")
    private String resultJson;

    /** 触发人 */
    @TableField("triggered_by")
    private String triggeredBy;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
