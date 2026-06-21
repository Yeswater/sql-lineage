package com.wateryes.sqllineage.domain.ai.port;

import com.wateryes.sqllineage.domain.ai.model.McpToolDefinition;

import java.util.List;

/**
 * MCP Tool 管理端口——定义 MCP 工具配置的持久化契约
 *
 * @author wateryes
 */
public interface McpToolPort {

    /**
     * 查询所有 MCP Tool 定义（含启用状态和调用数）
     *
     * @return Tool 定义列表
     */
    List<McpToolDefinition> findAllTools();

    /**
     * 更新指定 Tool 的启用状态
     *
     * @param toolName Tool 名称
     * @param enabled  是否启用
     */
    void updateToolEnabled(String toolName, boolean enabled);

    /**
     * 记录一次 Tool 调用
     *
     * @param toolName Tool 名称
     */
    void recordToolCall(String toolName);

    /**
     * 获取 MCP Server 运行状态
     *
     * @return true 表示运行中
     */
    boolean isMcpServerRunning();

    /**
     * 指定 Tool 是否启用（默认启用）
     *
     * @param toolName Tool 名称
     * @return 是否启用
     */
    boolean isToolEnabled(String toolName);
}
