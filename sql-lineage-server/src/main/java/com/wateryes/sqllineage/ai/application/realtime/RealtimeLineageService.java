package com.wateryes.sqllineage.ai.application.realtime;

import com.wateryes.sqllineage.ai.domain.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.ai.domain.port.RealtimeLineagePort;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 实时血缘追踪服务
 * <p>
 * 管理 CDC 事件的消费、分析和查询。
 * MVP 阶段通过 Spring Scheduler 每 30 秒生成一个模拟 SQL 事件，每 10 秒消费队列。
 * 生产环境可替换为 Kafka/Flink 等数据管道。
 *
 * @author wateryes
 */
@Service
public class RealtimeLineageService {

    private static final Logger log = LoggerFactory.getLogger(RealtimeLineageService.class);

    @Autowired(required = false)
    private RealtimeLineagePort realtimeLineagePort;

    @Autowired(required = false)
    private LineageAnalysisPort lineageAnalysisPort;

    /** 内存队列——模拟实时事件缓冲 */
    private final Queue<RealtimeLineageEvent> pendingEvents = new ConcurrentLinkedQueue<>();

    /** 连接状态 */
    private boolean connected = false;

    /** 模拟事件计数器 */
    private long eventCounter = 0;

    /**
     * 模拟 Kafka 消息消费（每 30 秒生成一个模拟 SQL 事件）
     * 生产环境替换为真实的 Kafka/Flink 消费者
     */
    @Scheduled(fixedDelay = 30000)
    public void simulateCdcEvent() {
        eventCounter++;
        RealtimeLineageEvent event = new RealtimeLineageEvent();
        event.setEventId("sim-" + eventCounter);
        event.setSource("模拟数据源");
        event.setSqlText("SELECT * FROM public.orders WHERE order_date >= CURRENT_DATE");
        event.setDialect("postgres");
        event.setCaptureTime(LocalDateTime.now());

        pendingEvents.offer(event);
        log.debug("模拟 CDC 事件入队: {}", event.getEventId());
    }

    /**
     * 处理待消费事件（每 10 秒处理一次队列中的事件）
     */
    @Scheduled(fixedDelay = 10000)
    public void processPendingEvents() {
        if (pendingEvents.isEmpty()) return;

        RealtimeLineageEvent event;
        while ((event = pendingEvents.poll()) != null) {
            try {
                long start = System.currentTimeMillis();
                if (lineageAnalysisPort != null) {
                    lineageAnalysisPort.analyzeLineage(event.getSqlText());
                }

                long elapsed = System.currentTimeMillis() - start;
                event.setLatencyMs(elapsed);
                event.setProcessTime(LocalDateTime.now());

                if (realtimeLineagePort != null) {
                    realtimeLineagePort.saveEvent(event);
                }
                connected = true;
            } catch (Exception e) {
                log.warn("实时血缘分析失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 获取实时血缘统计
     *
     * @return 包含连接状态、今日处理数、队列大小的 Map
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("connected", connected);
        stats.put("todayProcessed", realtimeLineagePort != null ? realtimeLineagePort.countTodayProcessed() : 0);
        stats.put("pendingQueueSize", pendingEvents.size());
        return stats;
    }

    /**
     * 获取最近 SQL 流
     *
     * @param page 页码
     * @param size 每页条数
     * @return 实时事件列表
     */
    public List<RealtimeLineageEvent> getSqlStream(int page, int size) {
        if (realtimeLineagePort == null) return Collections.emptyList();
        return realtimeLineagePort.getRecentSqlStream(page, size);
    }
}
