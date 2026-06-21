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
 * Prompt 模板实体——对应 lineage.prompt_template
 */
@TableName("prompt_template")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromptTemplateEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** Prompt 键（对应 PromptKey.configKey） */
    @TableField("prompt_key")
    private String promptKey;

    /** Prompt 正文 */
    @TableField("content")
    private String content;

    /** 版本号 */
    @TableField("version")
    private String version;

    /** 状态：ACTIVE / INACTIVE */
    @TableField("status")
    private String status;

    /** 最后更新人 */
    @TableField("updated_by")
    private String updatedBy;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 最后更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
