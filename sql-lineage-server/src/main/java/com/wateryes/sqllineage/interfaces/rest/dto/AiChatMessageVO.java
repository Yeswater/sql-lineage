package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * AI 对话消息 VO（含 Tool 调用元数据）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiChatMessageVO {

    /** 消息 ID */
    private Long id;

    /** 角色：user / assistant */
    private String role;

    /** 消息正文 */
    private String content;

    /** Tool 调用列表 */
    private List<ChatToolCallVO> toolCalls;

    /** 关联异步分析任务 ID */
    private String taskId;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
