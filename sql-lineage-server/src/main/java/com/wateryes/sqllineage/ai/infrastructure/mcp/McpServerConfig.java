package com.wateryes.sqllineage.ai.infrastructure.mcp;

import com.wateryes.sqllineage.ai.application.mcp.McpStatusService;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MCP Server 配置——注册 MCP Tool 回调
 * <p>
 * 使用 Spring AI MCP Server WebMvc 框架，将 Spring Bean 方法暴露为 MCP Tool。
 * 通过 MethodToolCallbackProvider 自动扫描带有 @Tool 注解的 Bean 方法。
 *
 * @author wateryes
 */
@Configuration
public class McpServerConfig {

    @Autowired
    private McpStatusService mcpStatusService;

    /**
     * 注册 MCP Tool 回调提供者
     * <p>
     * 将 McpToolService 中的 @Tool 方法注册为 MCP Server 的 Tool。
     *
     * @return ToolCallbackProvider 实例
     */
    @Bean
    public ToolCallbackProvider mcpToolCallbackProvider() {
        return MethodToolCallbackProvider.builder()
                .toolObjects(
                        new McpToolService(mcpStatusService)
                )
                .build();
    }
}
