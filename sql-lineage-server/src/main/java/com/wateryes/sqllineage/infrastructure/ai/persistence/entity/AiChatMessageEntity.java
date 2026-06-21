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
 * AI 对话消息实体——对应 lineage.ai_chat_message
 */
@TableName("ai_chat_message")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiChatMessageEntity {

    /** 消息 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会话 ID */
    @TableField("session_id")
    private Long sessionId;

    /** 角色：user / assistant */
    private String role;

    /** 消息内容 */
    private String content;

    /** Tool 调用 JSON（ChatToolCallVO 数组） */
    @TableField("tool_calls_json")
    private String toolCallsJson;

    /** 关联异步分析任务 ID */
    @TableField("task_id")
    private String taskId;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
