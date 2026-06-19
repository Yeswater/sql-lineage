package com.wateryes.sqllineage.application.ai.realtime;

import com.wateryes.sqllineage.application.lineage.ParserLineageAnalysisUseCase;
import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.domain.ai.port.RealtimeLineagePort;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.config.RealtimeProperties;
import com.wateryes.sqllineage.infrastructure.mq.RealtimeSqlMessage;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeFlowGraphVO;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeGraphNodeVO;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeGraphRelationVO;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeSqlStreamPageVO;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 实时血缘追踪服务
 * <p>
 * 通过 RocketMQ 接收 CDC 捕获的 SQL，执行血缘分析并写入 realtime_sql_log。
 * 外部采集端或 {@link RealtimeCdcSimulator} 向 Topic {@code SQL_LINEAGE_REALTIME} 发布消息。
 */
@Service
public class RealtimeLineageService {

    private static final Logger log = LoggerFactory.getLogger(RealtimeLineageService.class);

    /** 判定 MQ 管道「活跃」的时间窗口（分钟） */
    private static final int CONNECTED_WINDOW_MINUTES = 5;

    @Autowired(required = false)
    private RealtimeLineagePort realtimeLineagePort;

    @Autowired(required = false)
    private ParserLineageAnalysisUseCase parserLineageAnalysisUseCase;

    @Autowired(required = false)
    private RocketMQTemplate rocketMQTemplate;

    @Autowired(required = false)
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired(required = false)
    private LineageRelationMapper relationMapper;

    @Autowired
    private RealtimeProperties realtimeProperties;

    /** RocketMQ 是否可用 */
    private volatile boolean mqAvailable;

    /** 最近一次成功消费实时消息的时间 */
    private volatile LocalDateTime lastConsumedAt;

    /**
     * 处理 RocketMQ 实时 SQL 消息
     *
     * @param message CDC 消息体
     */
    public void handleRealtimeMessage(RealtimeSqlMessage message) {
        if (message == null || message.getSqlText() == null || message.getSqlText().isBlank()) {
            return;
        }
        mqAvailable = rocketMQTemplate != null;
        long start = System.currentTimeMillis();

        RealtimeLineageEvent event = new RealtimeLineageEvent();
        event.setEventId(message.getEventId());
        event.setSource(message.getSource());
        event.setSqlText(message.getSqlText());
        event.setDialect(message.getDialect());
        event.setCaptureTime(message.getCaptureTime() != null ? message.getCaptureTime() : LocalDateTime.now());

        Long analysisId = null;
        try {
            if (parserLineageAnalysisUseCase != null) {
                SqlLineageResult result = parserLineageAnalysisUseCase.analyze(
                        message.getSqlText(), message.getDialect());
                if (result != null && result.getAnalysisId() != null) {
                    analysisId = result.getAnalysisId();
                }
            }
        } catch (Exception e) {
            log.warn("实时血缘分析失败: eventId={}, msg={}", message.getEventId(), e.getMessage());
        }

        event.setAnalysisId(analysisId);
        event.setLatencyMs(System.currentTimeMillis() - start);
        event.setProcessTime(LocalDateTime.now());

        if (realtimeLineagePort != null) {
            realtimeLineagePort.saveEvent(event);
        }
        lastConsumedAt = LocalDateTime.now();
    }

    /**
     * 获取实时血缘统计
     *
     * @return 包含 RocketMQ 状态、今日处理数、平均延迟等
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        boolean mqOnline = rocketMQTemplate != null;
        stats.put("mqOnline", mqOnline);
        stats.put("connected", mqOnline && isPipelineActive());
        stats.put("todayProcessed", realtimeLineagePort != null ? realtimeLineagePort.countTodayProcessed() : 0);
        stats.put("pendingQueueSize", 0);
        stats.put("avgLatencyMs", computeAvgLatencyMs());
        stats.put("lastConsumedAt", lastConsumedAt != null ? lastConsumedAt.toString() : null);
        return stats;
    }

    /**
     * 分页查询实时 SQL 流
     *
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    public RealtimeSqlStreamPageVO getSqlStreamPage(int page, int size) {
        if (realtimeLineagePort == null) {
            return RealtimeSqlStreamPageVO.builder()
                    .records(List.of())
                    .total(0)
                    .page(page)
                    .size(size)
                    .build();
        }
        List<RealtimeLineageEvent> records = realtimeLineagePort.getRecentSqlStream(page, size);
        long total = realtimeLineagePort.countSqlStream();
        return RealtimeSqlStreamPageVO.builder()
                .records(records)
                .total(total)
                .page(page)
                .size(size)
                .build();
    }

    /**
     * 聚合最近实时事件的表节点与字段关系，供前端流图渲染
     *
     * @param limit 参与聚合的最近事件条数上限
     * @return 流图数据
     */
    public RealtimeFlowGraphVO buildFlowGraph(int limit) {
        int configuredLimit = realtimeProperties.getFlowGraphLimit();
        int effectiveLimit = limit > 0 ? Math.min(limit, configuredLimit) : configuredLimit;
        if (realtimeLineagePort == null || tableNodeMapper == null || relationMapper == null) {
            return emptyFlowGraph(0);
        }

        List<RealtimeLineageEvent> events = realtimeLineagePort.getRecentSqlStream(1, effectiveLimit);
        Set<Long> analysisIds = new LinkedHashSet<>();
        int analyzedEventCount = 0;
        for (RealtimeLineageEvent event : events) {
            if (event.getAnalysisId() != null) {
                analysisIds.add(event.getAnalysisId());
                analyzedEventCount++;
            }
        }

        Map<String, RealtimeGraphNodeVO> nodeMap = new LinkedHashMap<>();
        Map<String, RealtimeGraphRelationVO> relationMap = new LinkedHashMap<>();

        for (Long analysisId : analysisIds) {
            List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);
            for (LineageTableNodeEntity node : nodes) {
                String key = node.getTableName() + "::" + node.getNodeType();
                nodeMap.putIfAbsent(key, RealtimeGraphNodeVO.builder()
                        .tableName(node.getTableName())
                        .alias(node.getAlias())
                        .nodeType(node.getNodeType())
                        .columns(node.getColumns())
                        .build());
            }
            List<LineageRelationEntity> relations = relationMapper.selectByAnalysisId(analysisId);
            for (LineageRelationEntity rel : relations) {
                String key = rel.getSourceTable() + "." + rel.getSourceColumn()
                        + "->" + rel.getTargetTable() + "." + rel.getTargetColumn();
                relationMap.putIfAbsent(key, RealtimeGraphRelationVO.builder()
                        .sourceTable(rel.getSourceTable())
                        .sourceColumn(rel.getSourceColumn())
                        .targetTable(rel.getTargetTable())
                        .targetColumn(rel.getTargetColumn())
                        .relationType(rel.getRelationType())
                        .build());
            }
        }

        return RealtimeFlowGraphVO.builder()
                .eventCount(analyzedEventCount)
                .analysisCount(analysisIds.size())
                .nodes(new ArrayList<>(nodeMap.values()))
                .relations(new ArrayList<>(relationMap.values()))
                .build();
    }

    private boolean isPipelineActive() {
        if (lastConsumedAt == null) {
            return false;
        }
        return lastConsumedAt.isAfter(LocalDateTime.now().minusMinutes(CONNECTED_WINDOW_MINUTES));
    }

    private long computeAvgLatencyMs() {
        if (realtimeLineagePort == null) {
            return 0;
        }
        List<RealtimeLineageEvent> recent = realtimeLineagePort.getRecentSqlStream(1, 20);
        if (recent.isEmpty()) {
            return 0;
        }
        long sum = 0;
        int count = 0;
        for (RealtimeLineageEvent event : recent) {
            if (event.getLatencyMs() > 0) {
                sum += event.getLatencyMs();
                count++;
            }
        }
        return count == 0 ? 0 : sum / count;
    }

    private RealtimeFlowGraphVO emptyFlowGraph(int eventCount) {
        return RealtimeFlowGraphVO.builder()
                .eventCount(eventCount)
                .analysisCount(0)
                .nodes(List.of())
                .relations(List.of())
                .build();
    }
}
