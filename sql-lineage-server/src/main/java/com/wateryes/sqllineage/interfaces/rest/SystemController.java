package com.wateryes.sqllineage.interfaces.rest;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.ai.LineageChatService;
import com.wateryes.sqllineage.application.lineage.AnalysisErrorLogService;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.AnalysisTaskService;
import com.wateryes.sqllineage.application.lineage.TaskQueryUseCase;
import com.wateryes.sqllineage.application.lineage.SqlLineageOrchestratorService;
import com.wateryes.sqllineage.application.lineage.ThreadPoolMonitorService;
import com.wateryes.sqllineage.application.system.SystemConfigUseCase;
import com.wateryes.sqllineage.application.system.SystemHealthService;
import com.wateryes.sqllineage.application.metadata.ContextMemoryService;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import com.wateryes.sqllineage.interfaces.rest.dto.AnalysisSubTaskVO;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemConfigItemVO;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemConfigUpdateItemDTO;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemHealthSummaryVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ThreadPoolStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统管理控制器
 * <p>
 * 提供线程池监控、错误日志管理、流程状态跟踪、智能对话等系统级功能。
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    @Autowired
    private ThreadPoolMonitorService threadPoolMonitorService;

    @Autowired
    private AnalysisErrorLogService errorLogService;

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private TaskQueryUseCase taskQueryUseCase;

    @Autowired
    private AnalysisFlowNodeService flowNodeService;

    @Autowired
    private SqlLineageOrchestratorService orchestratorService;

    @Autowired(required = false)
    private LineageChatService chatService;

    @Autowired(required = false)
    private ContextMemoryService contextMemoryService;

    @Autowired
    private SystemHealthService systemHealthService;

    @Autowired
    private SystemConfigUseCase systemConfigUseCase;

    @Value("${sqlglot.sidecar.url:http://localhost:8081}")
    private String sidecarUrl;

    @Value("${sqlglot.sidecar.enabled:false}")
    private boolean sidecarEnabled;

    private final RestClient restClient = RestClient.builder().build();

    // ========== 系统健康摘要 ==========

    /**
     * 获取系统健康摘要（状态栏轮询降级接口）
     *
     * @return Sidecar、MCP、DB、MQ 及业务统计
     */
    @GetMapping("/health/summary")
    public Result<SystemHealthSummaryVO> getHealthSummary() {
        return Result.success(systemHealthService.buildHealthSummary());
    }

    // ========== 线程池监控 ==========

    /**
     * 获取所有线程池运行状态
     */
    @GetMapping("/thread-pools")
    public Result<List<ThreadPoolStatus>> getThreadPoolStatus() {
        return Result.success(threadPoolMonitorService.getAllPoolStatus());
    }

    /**
     * 动态调整线程池并发量
     */
    @PutMapping("/thread-pools/{poolName}")
    public Result<ThreadPoolStatus> updateThreadPool(
            @PathVariable String poolName,
            @RequestBody Map<String, Integer> params) {
        int corePoolSize = params.getOrDefault("corePoolSize", 0);
        int maxPoolSize = params.getOrDefault("maxPoolSize", 0);
        if (corePoolSize < 1 || maxPoolSize < 1) {
            return Result.badRequest("corePoolSize 和 maxPoolSize 必须大于 0");
        }
        ThreadPoolStatus status = threadPoolMonitorService.resizePool(poolName, corePoolSize, maxPoolSize);
        return Result.success(status);
    }

    // ========== 批处理任务 ==========

    /**
     * 分页查询批处理任务列表
     */
    @GetMapping("/tasks/recent")
    public Result<IPage<AnalysisTaskEntity>> getRecentTasks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return Result.success(taskService.listRecent(page, size));
    }

    /**
     * 查询任务详情（含关联的错误日志和流程节点）
     */
    @GetMapping("/tasks/{taskId}")
    public Result<Map<String, Object>> getTaskDetail(@PathVariable String taskId) {
        return taskQueryUseCase.getTaskDetail(taskId)
                .map(Result::success)
                .orElseGet(() -> Result.notFound("任务不存在: " + taskId));
    }

    /**
     * 列出批次任务下的 SQL 子任务
     */
    @GetMapping("/tasks/{taskId}/sub-tasks")
    public Result<List<AnalysisSubTaskVO>> listSubTasks(@PathVariable String taskId) {
        return Result.success(taskQueryUseCase.listSubTasks(taskId));
    }

    // ========== 系统配置 ==========

    /**
     * 获取全部系统配置（含说明）
     */
    @GetMapping("/config")
    public Result<List<SystemConfigItemVO>> listSystemConfig() {
        return Result.success(systemConfigUseCase.listAll());
    }

    /**
     * 批量更新系统配置
     */
    @PutMapping("/config")
    public Result<Void> updateSystemConfig(@RequestBody List<SystemConfigUpdateItemDTO> items) {
        systemConfigUseCase.updateBatch(items);
        return Result.success();
    }

    /**
     * 获取 MCP Server 接入 Markdown 文档
     */
    @GetMapping("/docs/mcp-integration")
    public Result<String> getMcpIntegrationDoc() {
        try {
            ClassPathResource resource = new ClassPathResource("docs/mcp-server-integration.md");
            String content = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
            return Result.success(content);
        } catch (Exception e) {
            return Result.error(404, "文档不存在");
        }
    }

    /**
     * 获取置信度与解析来源说明 Markdown 文档
     */
    @GetMapping("/docs/confidence-scoring")
    public Result<String> getConfidenceScoringDoc() {
        try {
            ClassPathResource resource = new ClassPathResource("docs/confidence-scoring.md");
            String content = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
            return Result.success(content);
        } catch (Exception e) {
            return Result.error(404, "文档不存在");
        }
    }

    // ========== 错误日志管理 ==========

    /**
     * 分页查询错误日志
     */
    @GetMapping("/error-logs")
    public Result<IPage<AnalysisErrorLogEntity>> listErrorLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String retryStatus) {
        return Result.success(errorLogService.queryErrorLogs(page, size, retryStatus));
    }

    /**
     * 重试单个错误日志
     */
    @PostMapping("/error-logs/{id}/retry")
    public Result<String> retryErrorLog(@PathVariable Long id) {
        String result = orchestratorService.retryErrorLog(id);
        return Result.success(result);
    }

    /**
     * 重试整个任务中所有待重试的错误
     */
    @PostMapping("/tasks/{taskId}/retry-all")
    public Result<String> retryTaskErrors(@PathVariable String taskId) {
        String result = orchestratorService.retryTaskErrors(taskId);
        return Result.success(result);
    }

    // ========== 流程状态跟踪 ==========

    /**
     * 查询某个分析记录的流程执行状态
     */
    @GetMapping("/flow-nodes")
    public Result<List<AnalysisFlowNodeEntity>> getFlowNodes(
            @RequestParam(required = false) String taskId,
            @RequestParam(required = false) Long analysisId) {
        if (taskId != null) {
            return Result.success(flowNodeService.findByTaskId(taskId));
        }
        if (analysisId != null) {
            return Result.success(flowNodeService.findByAnalysisId(analysisId));
        }
        return Result.badRequest("请提供 taskId 或 analysisId");
    }

    // ========== SQLGlot Sidecar 状态检查 ==========

    /**
     * 检查 SQLGlot Sidecar 连接状态
     * <p>
     * 代理调用 Sidecar 的 /health 接口，返回连接状态、版本、方言数、响应延迟。
     * 若 Sidecar 未启用，直接返回 disconnected 状态。
     * </p>
     */
    @GetMapping("/parser/sidecar-status")
    public Result<Map<String, Object>> getSidecarStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("enabled", sidecarEnabled);
        status.put("connected", false);
        status.put("version", "");
        status.put("dialectCount", 0);
        status.put("latencyMs", 0);

        if (!sidecarEnabled) {
            status.put("connected", false);
            return Result.success(status);
        }

        long start = System.currentTimeMillis();
        try {
            Map<String, Object> health = restClient.get()
                    .uri(URI.create(sidecarUrl + "/health"))
                    .retrieve()
                    .body(new org.springframework.core.ParameterizedTypeReference<>() {});
            long elapsed = System.currentTimeMillis() - start;

            status.put("connected", true);
            status.put("version", health != null ? health.getOrDefault("sqlglot_version", "") : "");
            status.put("dialectCount", health != null ? health.getOrDefault("dialect_count", 0) : 0);
            status.put("latencyMs", (int) elapsed);
        } catch (Exception e) {
            status.put("connected", false);
            status.put("error", e.getMessage());
        }

        return Result.success(status);
    }

    // ========== AI 智能对话 ==========

    /**
     * AI 智能对话
     * <p>
     * 已废弃，由 {@link com.wateryes.sqllineage.interfaces.rest.AiController#chat(Map)} 替代，
     * 路径为 POST /api/v1/ai/chat。保留兼容直到前端全部迁移。
     *
     * @deprecated 使用 AiController#chat(Map) 替代
     */
    @Deprecated
    @PostMapping("/chat")
    public Result<Map<String, String>> chat(
            @RequestBody Map<String, Object> request) {
        if (chatService == null) {
            return Result.error(503, "AI 聊天服务未启用");
        }

        Long analysisId = request.get("analysisId") != null
                ? Long.valueOf(request.get("analysisId").toString()) : null;
        String message = request.get("message") != null
                ? request.get("message").toString() : "";
        String history = request.get("history") != null
                ? request.get("history").toString() : "[]";

        if (message.isBlank()) {
            return Result.badRequest("消息不能为空");
        }

        String reply = chatService.chat(analysisId, message, history);
        Map<String, String> result = new HashMap<>();
        result.put("reply", reply);
        return Result.success(result);
    }

    // ========== 上下文记忆（OpenCode 兼容） ==========

    /**
     * 获取所有上下文记忆（OpenCode 格式）
     */
    @GetMapping("/memories")
    public Result<String> getAllMemories() {
        if (contextMemoryService == null) {
            return Result.error(503, "上下文记忆服务未启用");
        }
        return Result.success(contextMemoryService.getAllMemories());
    }

    /**
     * 清除所有上下文记忆
     */
    @DeleteMapping("/memories")
    public Result<String> clearMemories() {
        if (contextMemoryService == null) {
            return Result.error(503, "上下文记忆服务未启用");
        }
        contextMemoryService.clearMemories();
        return Result.success("已清除所有上下文记忆");
    }
}
