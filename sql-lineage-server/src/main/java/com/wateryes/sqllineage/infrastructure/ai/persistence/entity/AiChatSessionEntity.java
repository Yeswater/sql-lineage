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
 * AI 对话会话实体——对应 lineage.ai_chat_session
 */
@TableName("ai_chat_session")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiChatSessionEntity {

    /** 会话 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户 ID */
    @TableField("user_id")
    private Long userId;

    /** 会话标题 */
    private String title;

    /** 关联分析 ID */
    @TableField("analysis_id")
    private Long analysisId;

    /** 使用的模型 ID */
    @TableField("model_id")
    private Long modelId;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
