package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程状态节点 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface AnalysisFlowNodeMapper extends BaseMapper<AnalysisFlowNodeEntity> {

    /**
     * 根据任务 ID 查询流程节点列表
     *
     * @param taskId 任务 ID
     */
    List<AnalysisFlowNodeEntity> selectByTaskId(@Param("taskId") String taskId);

    /**
     * 根据分析记录 ID 查询流程节点列表
     *
     * @param analysisId 分析记录 ID
     */
    List<AnalysisFlowNodeEntity> selectByAnalysisId(@Param("analysisId") Long analysisId);

    /**
     * 更新节点状态、输出数据、错误信息、耗时和完成时间
     *
     * @param id           主键 ID
     * @param nodeStatus   节点状态
     * @param outputData   节点输出摘要（JSON）
     * @param errorMessage 节点错误信息
     * @param durationMs   执行耗时（毫秒）
     * @param completedAt  节点完成时间
     */
    int updateNodeStatus(@Param("id") Long id, @Param("nodeStatus") String nodeStatus,
                         @Param("outputData") String outputData, @Param("errorMessage") String errorMessage,
                         @Param("durationMs") Long durationMs, @Param("completedAt") LocalDateTime completedAt);

    /**
     * 根据任务 ID 前缀查询流程节点（子任务 taskId#index）
     *
     * @param taskIdPrefix 任务 ID 前缀
     */
    List<AnalysisFlowNodeEntity> selectByTaskIdPrefix(@Param("taskIdPrefix") String taskIdPrefix);

    /**
     * 按子任务 task_id 批量写入 analysis_id
     */
    int updateAnalysisIdByTaskId(@Param("taskId") String taskId, @Param("analysisId") Long analysisId);
}
