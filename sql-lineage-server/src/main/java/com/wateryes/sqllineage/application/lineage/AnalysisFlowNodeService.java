package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisFlowNodeMapper;
import com.wateryes.sqllineage.infrastructure.websocket.RealtimePushService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程节点状态跟踪服务
 * <p>
 * 记录 Spring AI Graph 流程中每个节点的执行状态，
 * 前端可通过此服务跟踪 SQL 解析的完整流程。
 *
 * @author wateryes
 */
@Service
public class AnalysisFlowNodeService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisFlowNodeService.class);

    @Autowired
    private AnalysisFlowNodeMapper flowNodeMapper;

    @Autowired(required = false)
    private RealtimePushService realtimePushService;

    /**
     * 创建流程节点记录
     *
     * @param taskId    任务 ID
     * @param nodeName  节点名称
     * @param nodeOrder 执行顺序
     * @param inputData 输入摘要
     * @return 创建的节点 ID
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long createNode(String taskId, String nodeName, int nodeOrder, String inputData) {
        AnalysisFlowNodeEntity entity = AnalysisFlowNodeEntity.builder()
                .taskId(taskId)
                .nodeName(nodeName)
                .nodeStatus("PENDING")
                .nodeOrder(nodeOrder)
                .inputData(inputData)
                .startedAt(LocalDateTime.now())
                .build();
        flowNodeMapper.insert(entity);
        pushNodeUpdate(entity.getId());
        return entity.getId();
    }

    /**
     * 标记节点为运行中
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markRunning(Long nodeId) {
        flowNodeMapper.update(null, new LambdaUpdateWrapper<AnalysisFlowNodeEntity>()
                .eq(AnalysisFlowNodeEntity::getId, nodeId)
                .set(AnalysisFlowNodeEntity::getNodeStatus, "RUNNING")
                .set(AnalysisFlowNodeEntity::getStartedAt, LocalDateTime.now()));
        pushNodeUpdate(nodeId);
    }

    /**
     * 标记节点为已完成
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCompleted(Long nodeId, String outputData, Long durationMs) {
        flowNodeMapper.updateNodeStatus(nodeId, "COMPLETED", outputData, null, durationMs, LocalDateTime.now());
        pushNodeUpdate(nodeId);
    }

    /**
     * 标记节点为失败
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long nodeId, String errorMessage, Long durationMs) {
        markFailed(nodeId, errorMessage, durationMs, null);
    }

    /**
     * 标记节点为失败（可附带 output_data，如 JSON 解析失败时的原始响应）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long nodeId, String errorMessage, Long durationMs, String outputData) {
        flowNodeMapper.updateNodeStatus(nodeId, "FAILED", outputData, errorMessage, durationMs, LocalDateTime.now());
        pushNodeUpdate(nodeId);
    }

    /**
     * 标记节点为跳过
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSkipped(Long nodeId, String reason) {
        flowNodeMapper.updateNodeStatus(nodeId, "SKIPPED", null, reason, 0L, LocalDateTime.now());
        pushNodeUpdate(nodeId);
    }

    private void pushNodeUpdate(Long nodeId) {
        if (realtimePushService == null || nodeId == null) {
            return;
        }
        AnalysisFlowNodeEntity entity = flowNodeMapper.selectById(nodeId);
        if (entity != null) {
            realtimePushService.pushFlowNodeUpdate(entity);
        }
    }

    /**
     * 设置节点关联的分析记录 ID
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void setAnalysisId(Long nodeId, Long analysisId) {
        AnalysisFlowNodeEntity entity = flowNodeMapper.selectById(nodeId);
        if (entity != null) {
            entity.setAnalysisId(analysisId);
            flowNodeMapper.updateById(entity);
        }
    }

    /**
     * 记录 StateGraph 到达 END 节点（子任务流程终结）
     *
     * @param subTaskId 子任务 ID（batchTaskId#index）
     * @param status    终结状态：COMPLETED / SKIPPED / FAILED
     * @param summary   输出摘要
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordGraphEnd(String subTaskId, String status, String summary) {
        if (subTaskId == null || subTaskId.isBlank()) {
            return;
        }
        List<AnalysisFlowNodeEntity> existing = flowNodeMapper.selectByTaskId(subTaskId);
        boolean already = existing.stream().anyMatch(n -> "__end__".equals(n.getNodeName()));
        if (already) {
            return;
        }
        Long nodeId = createNode(subTaskId, "__end__", 100, summary != null ? summary : "流程到达 END");
        if ("FAILED".equals(status)) {
            markFailed(nodeId, summary, 0L);
        } else if ("SKIPPED".equals(status)) {
            markSkipped(nodeId, summary);
        } else {
            markCompleted(nodeId, summary, 0L);
        }
    }

    /**
     * 构建子任务 flow 标识（批次 taskId + SQL 序号）
     */
    public static String buildSubTaskId(String batchTaskId, int sqlIndex) {
        return batchTaskId + "#" + sqlIndex;
    }

    /**
     * 按子任务 task_id 批量写入 analysis_id
     */
    public void bindAnalysisToSubTask(String subTaskId, Long analysisId) {
        if (subTaskId == null || subTaskId.isBlank() || analysisId == null) {
            return;
        }
        flowNodeMapper.updateAnalysisIdByTaskId(subTaskId, analysisId);
    }

    /**
     * 查询批次任务下所有子任务的流程节点
     */
    public List<AnalysisFlowNodeEntity> findSubTaskNodes(String batchTaskId) {
        if (batchTaskId == null || batchTaskId.isBlank()) {
            return List.of();
        }
        return flowNodeMapper.selectByTaskIdPrefix(batchTaskId + "#");
    }

    /**
     * 根据 taskId 查询所有流程节点
     */
    public List<AnalysisFlowNodeEntity> findByTaskId(String taskId) {
        return flowNodeMapper.selectByTaskId(taskId);
    }

    /**
     * 根据 analysisId 查询流程节点
     */
    public List<AnalysisFlowNodeEntity> findByAnalysisId(Long analysisId) {
        return flowNodeMapper.selectByAnalysisId(analysisId);
    }
}
