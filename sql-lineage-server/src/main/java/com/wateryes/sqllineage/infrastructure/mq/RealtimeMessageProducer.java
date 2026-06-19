package com.wateryes.sqllineage.infrastructure.mq;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * 实时血缘消息生产者——将 CDC 捕获的 SQL 发布到 RocketMQ
 */
@Component
public class RealtimeMessageProducer {

    private static final Logger log = LoggerFactory.getLogger(RealtimeMessageProducer.class);

    /** 实时 SQL 捕获 Topic */
    public static final String TOPIC_LINEAGE_REALTIME = "SQL_LINEAGE_REALTIME";

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Autowired(required = false)
    private RocketMQTemplate rocketMQTemplate;

    /**
     * 发送实时 SQL 捕获消息
     *
     * @param message 实时消息体
     * @return 是否已提交发送（MQ 未配置时返回 false）
     */
    public boolean publish(RealtimeSqlMessage message) {
        if (rocketMQTemplate == null) {
            log.warn("RocketMQ 未配置，跳过实时消息发布: eventId={}", message.getEventId());
            return false;
        }
        try {
            String payload = objectMapper.writeValueAsString(message);
            rocketMQTemplate.asyncSend(TOPIC_LINEAGE_REALTIME,
                    MessageBuilder.withPayload(payload).build(),
                    new org.apache.rocketmq.client.producer.SendCallback() {
                        @Override
                        public void onSuccess(org.apache.rocketmq.client.producer.SendResult result) {
                            log.debug("实时 SQL 消息发送成功: eventId={}, msgId={}",
                                    message.getEventId(), result.getMsgId());
                        }

                        @Override
                        public void onException(Throwable e) {
                            log.error("实时 SQL 消息发送失败: eventId={}", message.getEventId(), e);
                        }
                    });
            return true;
        } catch (JsonProcessingException e) {
            log.error("实时 SQL 消息序列化失败: eventId={}", message.getEventId(), e);
            return false;
        }
    }
}
