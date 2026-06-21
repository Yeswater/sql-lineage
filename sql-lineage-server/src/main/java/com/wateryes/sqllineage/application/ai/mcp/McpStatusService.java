package com.wateryes.sqllineage.application.ai.mcp;

import com.wateryes.sqllineage.domain.ai.model.McpToolDefinition;
import com.wateryes.sqllineage.domain.ai.port.McpToolPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP Server 状态管理服务
 * <p>
 * 职责：
 * 1. 查询 MCP Server 运行状态
 * 2. 管理 Tool 启用/禁用配置
 * 3. 记录 Tool 调用统计
 *
 * @author wateryes
 */
@Service
public class McpStatusService {

    @Autowired
    private McpToolPort mcpToolPort;

    /**
     * 获取 MCP Server 运行状态及 Tool 列表
     *
     * @return 包含 running 和 tools 的 Map
     */
    public Map<String, Object> getStatus() {
        List<McpToolDefinition> tools = mcpToolPort.findAllTools();
        boolean running = mcpToolPort.isMcpServerRunning();
        Map<String, Object> result = new HashMap<>();
        result.put("running", running);
        result.put("tools", tools);
        return result;
    }

    /**
     * 更新 Tool 启用/禁用状态
     *
     * @param toolName Tool 名称
     * @param enabled  是否启用
     */
    public void updateToolConfig(String toolName, boolean enabled) {
        mcpToolPort.updateToolEnabled(toolName, enabled);
    }

    /**
     * 记录 Tool 调用
     *
     * @param toolName Tool 名称
     */
    public void recordToolCall(String toolName) {
        mcpToolPort.recordToolCall(toolName);
    }

    /**
     * 判断 Tool 是否启用
     */
    public boolean isToolEnabled(String toolName) {
        return mcpToolPort.isToolEnabled(toolName);
    }
}
