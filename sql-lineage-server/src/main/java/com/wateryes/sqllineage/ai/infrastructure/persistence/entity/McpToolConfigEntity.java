package com.wateryes.sqllineage.ai.infrastructure.persistence.entity;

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

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** Tool 名称 */
    @TableField("tool_name")
    private String toolName;

    /** Tool 描述 */
    private String description;

    /** 是否启用 */
    private Boolean enabled;

    /** 今日调用次数 */
    @TableField("today_call_count")
    private Integer todayCallCount;

    /** 统计日期 */
    @TableField("stats_date")
    private LocalDate statsDate;

    /** 创建时间 */
    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    private LocalDateTime gmtCreate;

    /** 更新时间 */
    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime gmtModified;
}
