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
 * Prompt 评测用例实体——对应 lineage.prompt_eval_case
 */
@TableName("prompt_eval_case")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromptEvalCaseEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 目标 Prompt 配置键 */
    @TableField("prompt_key")
    private String promptKey;

    /** 用例名称 */
    @TableField("case_name")
    private String caseName;

    /** 输入文本（问题或 SQL） */
    @TableField("input_text")
    private String inputText;

    /** 期望关键词（逗号分隔） */
    @TableField("expect_keywords")
    private String expectKeywords;

    /** 是否内置用例 */
    @TableField("builtin")
    private Boolean builtin;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 最后更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
