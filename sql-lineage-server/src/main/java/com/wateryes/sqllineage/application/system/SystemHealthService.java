package com.wateryes.sqllineage.application.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.application.ai.mcp.McpStatusService;
import com.wateryes.sqllineage.application.lineage.ThreadPoolMonitorService;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AutoFixLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AutoFixLogMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisErrorLogMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.DbHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.McpHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.MiddlewareHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.MqHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.OpsHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ResourceUsageVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ServiceHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.SidecarHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemHealthSummaryVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ThreadPoolStatus;
import com.wateryes.sqllineage.interfaces.rest.dto.ThreadPoolSummaryVO;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import javax.sql.DataSource;
import java.net.URI;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 系统健康状态聚合服务
 */
@Service
public class SystemHealthService {

    @Value("${sqlglot.sidecar.url:http://localhost:8081}")
    private String sidecarUrl;

    @Value("${sqlglot.sidecar.enabled:false}")
    private boolean sidecarEnabled;

    @Autowired
    private McpStatusService mcpStatusService;

    @Autowired
    private ThreadPoolMonitorService threadPoolMonitorService;

    @Autowired
    private AnalysisErrorLogMapper errorLogMapper;

    @Autowired
    private AutoFixLogMapper autoFixLogMapper;

    @Autowired
    private DataSource dataSource;

    @Autowired(required = false)
    private RocketMQTemplate rocketMQTemplate;

    private final RestClient restClient = RestClient.builder().build();

    /**
     * 构建系统健康摘要
     *
     * @return 健康摘要 VO
     */
    public SystemHealthSummaryVO buildHealthSummary() {
        return SystemHealthSummaryVO.builder()
                .sidecar(buildSidecarHealth())
                .mcp(buildMcpHealth())
                .kafka(buildMqHealth())
                .db(buildDbHealth())
                .pendingReview(countPendingReview())
                .pendingRetry(countPendingRetry())
                .queueBacklog(countQueueBacklog())
                .threadPools(buildThreadPoolSummary())
                .build();
    }

    /**
     * 构建运维中心健康看板数据
     *
     * @return 运维健康 VO
     */
    public OpsHealthVO buildOpsHealth() {
        SystemHealthSummaryVO summary = buildHealthSummary();
        return OpsHealthVO.builder()
                .services(buildServiceList(summary))
                .middleware(buildMiddlewareList(summary))
                .resources(buildResourceUsage())
                .threadPools(summary.getThreadPools())
                .build();
    }

    private SidecarHealthVO buildSidecarHealth() {
        if (!sidecarEnabled) {
            return SidecarHealthVO.builder().online(false).latency(0).build();
        }
        long start = System.currentTimeMillis();
        try {
            Map<String, Object> health = restClient.get()
                    .uri(URI.create(sidecarUrl + "/health"))
                    .retrieve()
                    .body(new org.springframework.core.ParameterizedTypeReference<>() {});
            int elapsed = (int) (System.currentTimeMillis() - start);
            return SidecarHealthVO.builder().online(health != null).latency(elapsed).build();
        } catch (Exception e) {
            return SidecarHealthVO.builder().online(false).latency(0).build();
        }
    }

    private McpHealthVO buildMcpHealth() {
        try {
            Map<String, Object> status = mcpStatusService.getStatus();
            boolean running = Boolean.TRUE.equals(status.get("running"));
            List<?> tools = (List<?>) status.getOrDefault("tools", List.of());
            return McpHealthVO.builder().online(running).toolCount(tools.size()).build();
        } catch (Exception e) {
            return McpHealthVO.builder().online(false).toolCount(0).build();
        }
    }

    private MqHealthVO buildMqHealth() {
        boolean online = rocketMQTemplate != null;
        return MqHealthVO.builder()
                .online(online)
                .lastConnected(online ? LocalDateTime.now().toString() : null)
                .build();
    }

    private DbHealthVO buildDbHealth() {
        try (Connection conn = dataSource.getConnection()) {
            int active = 0;
            int max = 10;
            if (dataSource instanceof com.zaxxer.hikari.HikariDataSource hikari) {
                var pool = hikari.getHikariPoolMXBean();
                if (pool != null) {
                    active = pool.getActiveConnections();
                    max = pool.getTotalConnections();
                }
            }
            return DbHealthVO.builder()
                    .online(conn.isValid(2))
                    .poolActive(active)
                    .poolMax(max)
                    .build();
        } catch (Exception e) {
            return DbHealthVO.builder().online(false).poolActive(0).poolMax(0).build();
        }
    }

    private long countPendingReview() {
        return autoFixLogMapper.selectCount(new LambdaQueryWrapper<AutoFixLogEntity>()
                .eq(AutoFixLogEntity::getFixAction, "PENDING"));
    }

    private long countPendingRetry() {
        return errorLogMapper.selectCount(new LambdaQueryWrapper<AnalysisErrorLogEntity>()
                .eq(AnalysisErrorLogEntity::getRetryStatus, "PENDING"));
    }

    private int countQueueBacklog() {
        return threadPoolMonitorService.getAllPoolStatus().stream()
                .mapToInt(ThreadPoolStatus::getQueueSize)
                .sum();
    }

    private List<ThreadPoolSummaryVO> buildThreadPoolSummary() {
        return threadPoolMonitorService.getAllPoolStatus().stream()
                .map(this::toThreadPoolSummary)
                .collect(Collectors.toList());
    }

    private ThreadPoolSummaryVO toThreadPoolSummary(ThreadPoolStatus pool) {
        int capacity = pool.getQueueSize() + pool.getQueueRemainingCapacity();
        int max = Math.max(1, pool.getMaximumPoolSize());
        int utilization = (int) Math.min(100, pool.getActiveCount() * 100.0 / max);
        return ThreadPoolSummaryVO.builder()
                .name(pool.getPoolName())
                .active(pool.getActiveCount())
                .max(pool.getMaximumPoolSize())
                .queueSize(pool.getQueueSize())
                .queueCapacity(capacity)
                .completed(pool.getCompletedTaskCount())
                .utilization(utilization)
                .build();
    }

    private List<ServiceHealthVO> buildServiceList(SystemHealthSummaryVO summary) {
        return List.of(
                ServiceHealthVO.builder()
                        .name("SQLGlot Sidecar")
                        .status(summary.getSidecar().isOnline() ? "UP" : "DOWN")
                        .latencyMs(summary.getSidecar().getLatency())
                        .build(),
                ServiceHealthVO.builder()
                        .name("MCP Server")
                        .status(summary.getMcp().isOnline() ? "UP" : "DOWN")
                        .latencyMs(0)
                        .build(),
                ServiceHealthVO.builder()
                        .name("分析引擎")
                        .status("UP")
                        .latencyMs(5)
                        .build()
        );
    }

    private List<MiddlewareHealthVO> buildMiddlewareList(SystemHealthSummaryVO summary) {
        return List.of(
                MiddlewareHealthVO.builder()
                        .name("Kafka")
                        .status(summary.getKafka().isOnline() ? "UP" : "DOWN")
                        .lag(0)
                        .build(),
                MiddlewareHealthVO.builder()
                        .name("PostgreSQL")
                        .status(summary.getDb().isOnline() ? "UP" : "DOWN")
                        .connections(summary.getDb().getPoolActive() + "/" + summary.getDb().getPoolMax())
                        .build()
        );
    }

    private ResourceUsageVO buildResourceUsage() {
        Runtime runtime = Runtime.getRuntime();
        long total = runtime.totalMemory();
        long free = runtime.freeMemory();
        long max = runtime.maxMemory();
        int memoryUsage = (int) Math.min(100, (total - free) * 100 / Math.max(1, max));

        com.sun.management.OperatingSystemMXBean osBean =
                (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        int cpuUsage = (int) Math.min(100, Math.round(osBean.getCpuLoad() * 100));
        if (cpuUsage < 0) {
            cpuUsage = 0;
        }

        java.io.File root = new java.io.File(".");
        long diskTotal = root.getTotalSpace();
        long diskFree = root.getFreeSpace();
        int diskUsage = diskTotal > 0
                ? (int) Math.min(100, (diskTotal - diskFree) * 100 / diskTotal)
                : 0;

        return ResourceUsageVO.builder()
                .cpuUsage(cpuUsage)
                .memoryUsage(memoryUsage)
                .diskUsage(diskUsage)
                .build();
    }
}
