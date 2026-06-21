package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * AI 对话回复 VO（含 Tool 调用）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatReplyVO {

    /** AI 回复正文 */
    private String reply;

    /** Tool 调用列表 */
    private List<ChatToolCallVO> toolCalls;
}
