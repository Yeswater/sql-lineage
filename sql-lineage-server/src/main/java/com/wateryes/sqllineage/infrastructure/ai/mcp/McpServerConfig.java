package com.wateryes.sqllineage.infrastructure.ai.mcp;

import com.wateryes.sqllineage.application.ai.mcp.McpStatusService;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MCP Server 配置——注册 MCP Tool 回调
 *
 * @author wateryes
 */
@Configuration
public class McpServerConfig {

    @Autowired
    private McpStatusService mcpStatusService;

    @Autowired
    private McpToolService mcpToolService;

    @Bean
    public ToolCallbackProvider mcpToolCallbackProvider() {
        return MethodToolCallbackProvider.builder()
                .toolObjects(mcpToolService)
                .build();
    }
}
