package com.wateryes.sqllineage.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.wateryes.sqllineage.application.ai.realtime.RealtimeLineageService;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 实时血缘 RocketMQ 消费者——接收 CDC SQL 并触发血缘分析
 */
@Component
@RocketMQMessageListener(
        topic = RealtimeMessageProducer.TOPIC_LINEAGE_REALTIME,
        consumerGroup = "sql-lineage-realtime-consumer-group",
        consumeMode = ConsumeMode.CONCURRENTLY,
        messageModel = MessageModel.CLUSTERING
)
public class RealtimeMessageConsumer implements RocketMQListener<MessageExt> {

    private static final Logger log = LoggerFactory.getLogger(RealtimeMessageConsumer.class);

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Autowired
    private RealtimeLineageService realtimeLineageService;

    @Override
    public void onMessage(MessageExt messageExt) {
        try {
            String body = new String(messageExt.getBody());
            RealtimeSqlMessage message = objectMapper.readValue(body, RealtimeSqlMessage.class);
            realtimeLineageService.handleRealtimeMessage(message);
        } catch (Exception e) {
            log.error("实时血缘消息消费失败: {}", e.getMessage(), e);
        }
    }
}
