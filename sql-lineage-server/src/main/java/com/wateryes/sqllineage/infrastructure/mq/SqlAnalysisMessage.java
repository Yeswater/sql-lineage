package com.wateryes.sqllineage.infrastructure.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * SQL 分析消息体——由 RocketMQ 传递
 * <p>
 * Excel 导入解析出 SQL 后，每条 SQL 封装为此消息发送到 MQ，
 * 消费者收到后异步执行血缘分析。
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SqlAnalysisMessage {

    /** 批处理任务 ID */
    private String taskId;

    /** SQL 文本 */
    private String sqlText;

    /** SQL 在批次中的索引 */
    private int sqlIndex;

    /** 是否启用 AI 分析（默认 true） */
    private Boolean enableAi;
}
