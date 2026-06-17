package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisFlowNodeMapper;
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
    }

    /**
     * 标记节点为已完成
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCompleted(Long nodeId, String outputData, Long durationMs) {
        flowNodeMapper.updateNodeStatus(nodeId, "COMPLETED", outputData, null, durationMs, LocalDateTime.now());
    }

    /**
     * 标记节点为失败
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(Long nodeId, String errorMessage, Long durationMs) {
        flowNodeMapper.updateNodeStatus(nodeId, "FAILED", null, errorMessage, durationMs, LocalDateTime.now());
    }

    /**
     * 标记节点为跳过
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSkipped(Long nodeId, String reason) {
        flowNodeMapper.updateNodeStatus(nodeId, "SKIPPED", null, reason, 0L, LocalDateTime.now());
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
