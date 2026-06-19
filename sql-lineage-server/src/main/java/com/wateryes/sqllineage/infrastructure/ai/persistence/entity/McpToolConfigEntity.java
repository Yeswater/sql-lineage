package com.wateryes.sqllineage.infrastructure.ai.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * MCP Server Tool 配置实体
 *
 * @author wateryes
 */
@TableName("ai_mcp_config")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class McpToolConfigEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("tool_name")
    private String toolName;

    private String description;

    private Boolean enabled;

    @TableField("today_call_count")
    private Integer todayCallCount;

    @TableField("stats_date")
    private LocalDate statsDate;

    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
