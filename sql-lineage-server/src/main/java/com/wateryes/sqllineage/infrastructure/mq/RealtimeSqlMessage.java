package com.wateryes.sqllineage.infrastructure.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 实时血缘 SQL 捕获消息体——由 RocketMQ 传递
 * <p>
 * 由 CDC 采集端或内置模拟器发布，消费者执行血缘分析并写入 realtime_sql_log。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeSqlMessage {

    /** 事件唯一 ID */
    private String eventId;

    /** 来源标识（如 production-pg、dwd-etl） */
    private String source;

    /** 捕获的 SQL 文本 */
    private String sqlText;

    /** SQL 方言（如 postgres、mysql） */
    private String dialect;

    /** SQL 被捕获的时间 */
    private LocalDateTime captureTime;
}
