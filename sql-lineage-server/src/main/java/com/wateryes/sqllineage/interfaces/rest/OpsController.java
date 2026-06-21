package com.wateryes.sqllineage.interfaces.rest;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.ops.OpsMonitoringUseCase;
import com.wateryes.sqllineage.application.lineage.AnalysisErrorLogService;
import com.wateryes.sqllineage.application.lineage.AnalysisTaskService;
import com.wateryes.sqllineage.application.lineage.SqlLineageOrchestratorService;
import com.wateryes.sqllineage.application.system.SystemHealthService;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import com.wateryes.sqllineage.interfaces.rest.dto.OpsMonitoringLinkVO;
import com.wateryes.sqllineage.interfaces.rest.dto.OpsErrorLogVO;
import com.wateryes.sqllineage.interfaces.rest.dto.OpsFlowTaskVO;
import com.wateryes.sqllineage.interfaces.rest.dto.OpsHealthVO;
import com.wateryes.sqllineage.interfaces.rest.dto.PageResultVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 运维中心控制器
 */
@RestController
@RequestMapping("/api/v1/ops")
public class OpsController {

    @Autowired
    private SystemHealthService systemHealthService;

    @Autowired
    private AnalysisErrorLogService errorLogService;

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private SqlLineageOrchestratorService orchestratorService;

    @Autowired
    private OpsMonitoringUseCase opsMonitoringUseCase;

    /**
     * 获取 Prometheus / Grafana 外链（运维中心跳转用）
     */
    @GetMapping("/monitoring-links")
    public Result<List<OpsMonitoringLinkVO>> listMonitoringLinks() {
        return Result.success(opsMonitoringUseCase.listMonitoringLinks());
    }

    /**
     * 获取运维健康看板数据
     */
    @GetMapping("/health")
    public Result<OpsHealthVO> getOpsHealth() {
        return Result.success(systemHealthService.buildOpsHealth());
    }

    /**
     * 分页查询错误日志
     */
    @GetMapping("/error-logs")
    public Result<PageResultVO<OpsErrorLogVO>> listErrorLogs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        int pageIndex = page <= 0 ? 1 : page;
        IPage<AnalysisErrorLogEntity> result = errorLogService.queryErrorLogs(pageIndex, size, status);

        List<OpsErrorLogVO> content = result.getRecords().stream()
                .map(this::toErrorLogVo)
                .collect(Collectors.toList());

        return Result.success(PageResultVO.<OpsErrorLogVO>builder()
                .content(content)
                .totalElements(result.getTotal())
                .totalPages(result.getPages())
                .page(pageIndex)
                .size(size)
                .build());
    }

    /**
     * 重试单条错误日志
     */
    @PutMapping("/error-logs/{id}/retry")
    public Result<String> retryErrorLog(@PathVariable Long id) {
        String result = orchestratorService.retryErrorLog(id);
        return Result.success(result);
    }

    /**
     * 批量重试所有待处理错误日志
     */
    @PutMapping("/error-logs/batch-retry")
    public Result<String> batchRetryErrorLogs() {
        List<AnalysisErrorLogEntity> pending = errorLogService.findPendingRetry(null);
        int success = 0;
        for (AnalysisErrorLogEntity log : pending) {
            try {
                orchestratorService.retryErrorLog(log.getId());
                success++;
            } catch (Exception ignored) {
                // 单条失败不中断批量
            }
        }
        return Result.success("已提交 " + success + " 条重试请求");
    }

    /**
     * 分页查询流程任务列表
     */
    @GetMapping("/flow-tasks")
    public Result<PageResultVO<OpsFlowTaskVO>> listFlowTasks(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        int pageIndex = page <= 0 ? 1 : page;
        IPage<AnalysisTaskEntity> result = taskService.listRecent(pageIndex, size);

        List<OpsFlowTaskVO> content = result.getRecords().stream()
                .map(this::toFlowTaskVo)
                .collect(Collectors.toList());

        return Result.success(PageResultVO.<OpsFlowTaskVO>builder()
                .content(content)
                .totalElements(result.getTotal())
                .totalPages(result.getPages())
                .page(pageIndex)
                .size(size)
                .build());
    }

    private OpsErrorLogVO toErrorLogVo(AnalysisErrorLogEntity entity) {
        return OpsErrorLogVO.builder()
                .id(entity.getId())
                .taskId(entity.getTaskId())
                .errorType(entity.getErrorType())
                .errorMessage(entity.getErrorMessage())
                .status(entity.getRetryStatus())
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null)
                .build();
    }

    private OpsFlowTaskVO toFlowTaskVo(AnalysisTaskEntity entity) {
        return OpsFlowTaskVO.builder()
                .taskId(entity.getTaskId())
                .sqlPreview(entity.getTaskName() != null ? entity.getTaskName() : entity.getTaskId())
                .tables(entity.getTotalCount() != null ? entity.getTotalCount() : 0)
                .status(entity.getTaskStatus())
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null)
                .build();
    }
}
