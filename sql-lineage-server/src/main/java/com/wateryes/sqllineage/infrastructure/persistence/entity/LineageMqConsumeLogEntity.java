package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * MQ 消费台账实体——保证 SQL 分析消息幂等与超时重发
 */
@TableName("lineage_mq_consume_log")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LineageMqConsumeLogEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("task_id")
    private String taskId;

    @TableField("sql_index")
    private Integer sqlIndex;

    @TableField("sql_text")
    private String sqlText;

    @TableField("enable_ai")
    private Boolean enableAi;

    /** 消费状态：PROCESSING / COMPLETED / FAILED */
    @TableField("consume_status")
    private String consumeStatus;

    @TableField("mq_msg_id")
    private String mqMsgId;

    @TableField("retry_count")
    private Integer retryCount;

    @TableField("started_at")
    private LocalDateTime startedAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
