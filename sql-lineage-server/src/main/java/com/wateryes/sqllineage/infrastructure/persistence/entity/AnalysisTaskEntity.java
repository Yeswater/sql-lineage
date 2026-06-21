package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 批处理任务实体
 */
@TableName("analysis_task")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisTaskEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 任务唯一标识（UUID） */
    @TableField("task_id")
    private String taskId;

    /** 任务名称（文件名等） */
    @TableField("task_name")
    private String taskName;

    /** 总 SQL 条数 */
    @TableField("total_count")
    private Integer totalCount;

    /** 成功条数 */
    @TableField("success_count")
    private Integer successCount;

    /** 失败条数 */
    @TableField("failed_count")
    private Integer failedCount;

    /** 跳过条数（已去重） */
    @TableField("skipped_count")
    private Integer skippedCount;

    /** 任务状态：PENDING / RUNNING / COMPLETED / FAILED */
    @TableField("task_status")
    private String taskStatus;

    /** 任务级错误信息 */
    @TableField("error_message")
    private String errorMessage;

    /** 开始时间 */
    @TableField("started_at")
    private LocalDateTime startedAt;

    /** 完成时间 */
    @TableField("completed_at")
    private LocalDateTime completedAt;

    /** 创建人用户 ID */
    @TableField("create_by")
    private Long createBy;

    /** 所属部门 ID */
    @TableField("dept_id")
    private Long deptId;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
