package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程状态节点实体
 */
@TableName("analysis_flow_node")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisFlowNodeEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属任务 ID */
    @TableField("task_id")
    private String taskId;

    /** 关联分析记录 ID */
    @TableField("analysis_id")
    private Long analysisId;

    /** 流程节点名称（如：SQL_NORMALIZE / EXTRACT_TABLES / AI_ANALYZE / PERSIST） */
    @TableField("node_name")
    private String nodeName;

    /** 节点状态：PENDING / RUNNING / COMPLETED / FAILED / SKIPPED */
    @TableField("node_status")
    private String nodeStatus;

    /** 节点执行顺序 */
    @TableField("node_order")
    private Integer nodeOrder;

    /** 节点输入摘要（JSON） */
    @TableField("input_data")
    private String inputData;

    /** 节点输出摘要（JSON） */
    @TableField("output_data")
    private String outputData;

    /** 节点错误信息 */
    @TableField("error_message")
    private String errorMessage;

    /** 节点开始时间 */
    @TableField("started_at")
    private LocalDateTime startedAt;

    /** 节点完成时间 */
    @TableField("completed_at")
    private LocalDateTime completedAt;

    /** 执行耗时（毫秒） */
    @TableField("duration_ms")
    private Long durationMs;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
