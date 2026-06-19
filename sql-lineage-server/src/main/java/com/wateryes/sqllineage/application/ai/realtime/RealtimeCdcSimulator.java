package com.wateryes.sqllineage.application.ai.realtime;

import com.wateryes.sqllineage.infrastructure.mq.RealtimeMessageProducer;
import com.wateryes.sqllineage.infrastructure.mq.RealtimeSqlMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 实时 CDC 模拟器——向 RocketMQ 发布多样化 SQL 样本（无真实 CDC 时用于联调/demo）
 * <p>
 * 生产环境由外部采集端直接发布 {@link RealtimeSqlMessage}，关闭本组件即可。
 * 定时间隔由 {@code sqllineage.realtime.simulator-interval-ms} 统一配置（默认 10 分钟）。
 */
@Component
@ConditionalOnProperty(name = "sqllineage.realtime.simulator-enabled", havingValue = "true", matchIfMissing = true)
public class RealtimeCdcSimulator {

    private static final Logger log = LoggerFactory.getLogger(RealtimeCdcSimulator.class);

    private static final List<SampleSql> SAMPLES = List.of(
            new SampleSql("生产库-PG", "postgres",
                    "INSERT INTO dwd.fact_order SELECT o.order_id, o.user_id, u.user_name FROM ods.orders o JOIN ods.users u ON o.user_id = u.user_id"),
            new SampleSql("生产库-PG", "postgres",
                    "INSERT INTO dws.trade_daily SELECT order_date, SUM(pay_amt) FROM dwd.fact_order GROUP BY order_date"),
            new SampleSql("分析库-CK", "clickhouse",
                    "CREATE TABLE rpt.gmv_summary AS SELECT shop_id, SUM(pay_amt) AS gmv FROM dwd.fact_order GROUP BY shop_id"),
            new SampleSql("生产库-PG", "postgres",
                    "UPDATE ads.shop_rank SET gmv = s.total_gmv FROM (SELECT shop_id, SUM(pay_amt) AS total_gmv FROM dws.trade_daily GROUP BY shop_id) s WHERE ads.shop_rank.shop_id = s.shop_id"),
            new SampleSql("生产库-PG", "postgres",
                    "SELECT * FROM dwd.fact_order WHERE order_date >= CURRENT_DATE")
    );

    private final AtomicLong counter = new AtomicLong(0);

    @Autowired
    private RealtimeMessageProducer realtimeMessageProducer;

    /**
     * 按配置间隔向 RocketMQ 发布一条轮换样本 SQL
     */
    @Scheduled(fixedDelayString = "${sqllineage.realtime.simulator-interval-ms:600000}")
    public void publishSampleEvent() {
        long seq = counter.incrementAndGet();
        SampleSql sample = SAMPLES.get((int) ((seq - 1) % SAMPLES.size()));
        RealtimeSqlMessage message = RealtimeSqlMessage.builder()
                .eventId("cdc-sim-" + seq)
                .source(sample.source())
                .sqlText(sample.sqlText())
                .dialect(sample.dialect())
                .captureTime(LocalDateTime.now())
                .build();
        boolean sent = realtimeMessageProducer.publish(message);
        if (sent) {
            log.debug("CDC 模拟消息已发布: eventId={}, source={}", message.getEventId(), message.getSource());
        }
    }

    private record SampleSql(String source, String dialect, String sqlText) {
    }
}
