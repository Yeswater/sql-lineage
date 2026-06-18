package com.wateryes.sqllineage.infrastructure.mq;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * SQL 分析消息生产者——将 SQL 分析任务发送到 RocketMQ
 * <p>
 * Excel 导入解析出 SQL 后，调用 {@link #sendSqlAnalysis(SqlAnalysisMessage)}
 * 将每条 SQL 作为独立消息发送，消费者端异步执行血缘分析。
 *
 * @author wateryes
 */
@Component
public class LineageMessageProducer {

    private static final Logger log = LoggerFactory.getLogger(LineageMessageProducer.class);

    /** RocketMQ Topic */
    public static final String TOPIC_SQL_ANALYSIS = "SQL_LINEAGE_ANALYSIS";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    /**
     * 发送单条 SQL 分析消息到 RocketMQ
     *
     * @param message SQL 分析消息
     */
    public void sendSqlAnalysis(SqlAnalysisMessage message) {
        try {
            String payload = objectMapper.writeValueAsString(message);
            Message<String> msg = MessageBuilder.withPayload(payload).build();
            rocketMQTemplate.asyncSend(TOPIC_SQL_ANALYSIS, msg,
                    new org.apache.rocketmq.client.producer.SendCallback() {
                @Override
                public void onSuccess(org.apache.rocketmq.client.producer.SendResult result) {
                    log.debug("SQL 分析消息发送成功: taskId={}, msgId={}",
                            message.getTaskId(), result.getMsgId());
                }
                @Override
                public void onException(Throwable e) {
                    log.error("SQL 分析消息发送失败: taskId={}, sql={}",
                            message.getTaskId(), truncate(message.getSqlText(), 60), e);
                }
            });
        } catch (JsonProcessingException e) {
            log.error("SQL 分析消息序列化失败: taskId={}", message.getTaskId(), e);
        }
    }

    /**
     * 批量发送多条 SQL 分析消息（Excel 导入场景）
     *
     * @param messages SQL 分析消息列表
     */
    public void sendBatch(java.util.List<SqlAnalysisMessage> messages) {
        for (SqlAnalysisMessage msg : messages) {
            sendSqlAnalysis(msg);
        }
        log.info("已发送 {} 条 SQL 分析消息到 RocketMQ", messages.size());
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "";
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "...";
    }
}
