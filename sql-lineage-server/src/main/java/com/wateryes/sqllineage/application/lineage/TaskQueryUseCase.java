package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 批处理任务查询用例——供 system/integration 等多 Controller 复用
 */
@Service
public class TaskQueryUseCase {

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private AnalysisErrorLogService errorLogService;

    @Autowired
    private AnalysisFlowNodeService flowNodeService;

    /**
     * 查询任务详情（含错误日志与流程节点）
     *
     * @param taskId 任务 ID
     * @return 详情 Map，不存在时返回 empty
     */
    public Optional<Map<String, Object>> getTaskDetail(String taskId) {
        Optional<AnalysisTaskEntity> taskOpt = taskService.findByTaskId(taskId);
        if (taskOpt.isEmpty()) {
            return Optional.empty();
        }

        List<AnalysisErrorLogEntity> errors = errorLogService.findByTaskId(taskId);
        List<AnalysisFlowNodeEntity> flowNodes = flowNodeService.findByTaskId(taskId);

        Map<String, Object> detail = new HashMap<>();
        detail.put("task", taskOpt.get());
        detail.put("errors", errors);
        detail.put("flowNodes", flowNodes);
        return Optional.of(detail);
    }
}
