package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * MCP 健康状态 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class McpHealthVO {

    /** 是否在线 */
    private boolean online;

    /** 可用 Tool 数量 */
    private int toolCount;
}
