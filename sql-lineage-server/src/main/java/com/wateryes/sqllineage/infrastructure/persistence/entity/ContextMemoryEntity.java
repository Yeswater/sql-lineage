package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 上下文记忆持久化实体
 */
@TableName("lineage_context_memory")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContextMemoryEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记忆键（如 table:users） */
    @TableField("memory_key")
    private String memoryKey;

    /** 记忆内容 */
    @TableField("memory_value")
    private String memoryValue;

    /** TTL（秒） */
    @TableField("ttl_seconds")
    private Long ttlSeconds;

    /** 创建时间戳（毫秒，用于过期判断） */
    @TableField("created_epoch_ms")
    private Long createdEpochMs;

    /** 创建时间 */
    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    /** 最后更新时间 */
    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
