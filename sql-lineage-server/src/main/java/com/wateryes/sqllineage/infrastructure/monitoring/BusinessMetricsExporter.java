package com.wateryes.sqllineage.infrastructure.monitoring;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisErrorLogMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.application.system.SystemHealthService;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemHealthSummaryVO;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 业务运营指标导出——供 Prometheus / Grafana 采集
 */
@Component
public class BusinessMetricsExporter {

    private static final Logger log = LoggerFactory.getLogger(BusinessMetricsExporter.class);

    private final LineageAnalysisMapper analysisMapper;
    private final LineageTableNodeMapper tableNodeMapper;
    private final AnalysisErrorLogMapper errorLogMapper;
    private final SystemHealthService systemHealthService;
    private final MeterRegistry meterRegistry;

    private final AtomicLong analysesTotal = new AtomicLong(0);
    private final AtomicLong analysesToday = new AtomicLong(0);
    private final AtomicLong tableNodesTotal = new AtomicLong(0);
    private final AtomicLong errorLogsTotal = new AtomicLong(0);
    private final AtomicLong sidecarOnline = new AtomicLong(0);
    private final AtomicLong sidecarLatencyMs = new AtomicLong(0);
    private final AtomicLong mcpOnline = new AtomicLong(0);
    private final AtomicLong mcpToolCount = new AtomicLong(0);
    private final AtomicLong mqOnline = new AtomicLong(0);
    private final AtomicLong dbPoolActive = new AtomicLong(0);
    private final AtomicLong dbPoolMax = new AtomicLong(0);
    private final AtomicLong pendingReview = new AtomicLong(0);
    private final AtomicLong pendingRetry = new AtomicLong(0);
    private final AtomicLong queueBacklog = new AtomicLong(0);

    public BusinessMetricsExporter(LineageAnalysisMapper analysisMapper,
                                   LineageTableNodeMapper tableNodeMapper,
                                   MeterRegistry meterRegistry,
                                   SystemHealthService systemHealthService,
                                   @Autowired(required = false) AnalysisErrorLogMapper errorLogMapper) {
        this.analysisMapper = analysisMapper;
        this.tableNodeMapper = tableNodeMapper;
        this.errorLogMapper = errorLogMapper;
        this.systemHealthService = systemHealthService;
        this.meterRegistry = meterRegistry;
    }

    /**
     * 注册 Micrometer Gauge 指标
     */
    @PostConstruct
    public void registerGauges() {
        meterRegistry.gauge("lineage_analyses_total", analysesTotal, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_analyses_today", analysesToday, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_table_nodes_total", tableNodesTotal, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_error_logs_total", errorLogsTotal, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_sidecar_online", sidecarOnline, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_sidecar_latency_ms", sidecarLatencyMs, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_mcp_online", mcpOnline, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_mcp_tool_count", mcpToolCount, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_mq_online", mqOnline, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_db_pool_active", dbPoolActive, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_db_pool_max", dbPoolMax, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_pending_review", pendingReview, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_pending_retry", pendingRetry, AtomicLong::doubleValue);
        meterRegistry.gauge("lineage_queue_backlog", queueBacklog, AtomicLong::doubleValue);
        refreshMetrics();
    }

    /**
     * 定时从数据库同步业务计数
     */
    @Scheduled(fixedDelayString = "${sqllineage.metrics.business-refresh-ms:60000}")
    public void refreshMetrics() {
        try {
            analysesTotal.set(analysisMapper.selectCount(null));

            LambdaQueryWrapper<LineageAnalysisEntity> todayQw = new LambdaQueryWrapper<>();
            todayQw.ge(LineageAnalysisEntity::getCreatedAt, LocalDateTime.of(LocalDate.now(), LocalTime.MIN));
            analysesToday.set(analysisMapper.selectCount(todayQw));

            tableNodesTotal.set(tableNodeMapper.selectCount(null));

            long errors = 0;
            if (errorLogMapper != null) {
                errors = errorLogMapper.selectCount(null);
            }
            errorLogsTotal.set(errors);

            SystemHealthSummaryVO health = systemHealthService.buildHealthSummary();
            sidecarOnline.set(health.getSidecar().isOnline() ? 1 : 0);
            sidecarLatencyMs.set(Math.max(0, health.getSidecar().getLatency()));
            mcpOnline.set(health.getMcp().isOnline() ? 1 : 0);
            mcpToolCount.set(Math.max(0, health.getMcp().getToolCount()));
            mqOnline.set(health.getMq().isOnline() ? 1 : 0);
            dbPoolActive.set(Math.max(0, health.getDb().getPoolActive()));
            dbPoolMax.set(Math.max(0, health.getDb().getPoolMax()));
            pendingReview.set(Math.max(0, health.getPendingReview()));
            pendingRetry.set(Math.max(0, health.getPendingRetry()));
            queueBacklog.set(Math.max(0, health.getQueueBacklog()));
        } catch (Exception ex) {
            log.warn("同步业务运营指标失败: {}", ex.getMessage());
        }
    }
}
