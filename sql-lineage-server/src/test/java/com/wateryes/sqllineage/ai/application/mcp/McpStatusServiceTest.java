package com.wateryes.sqllineage.ai.application.mcp;

import com.wateryes.sqllineage.ai.domain.model.McpToolDefinition;
import com.wateryes.sqllineage.ai.domain.port.McpToolPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * McpStatusService 单元测试
 * <p>
 * 覆盖：获取状态、更新 Tool 配置、记录调用
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("McpStatusService MCP 状态管理服务测试")
class McpStatusServiceTest {

    @Mock
    private McpToolPort mcpToolPort;

    @InjectMocks
    private McpStatusService mcpStatusService;

    @Test
    @DisplayName("getStatus 应返回运行状态和 Tool 列表")
    void getStatus() {
        List<McpToolDefinition> tools = List.of(
                new McpToolDefinition("analyze_lineage", "SQL 血缘分析", true, 10),
                new McpToolDefinition("query_lineage", "查询血缘", true, 5)
        );
        when(mcpToolPort.findAllTools()).thenReturn(tools);
        when(mcpToolPort.isMcpServerRunning()).thenReturn(true);

        Map<String, Object> status = mcpStatusService.getStatus();

        assertNotNull(status);
        assertTrue((Boolean) status.get("running"));
        assertNotNull(status.get("tools"));
        List<McpToolDefinition> resultTools = (List<McpToolDefinition>) status.get("tools");
        assertEquals(2, resultTools.size());
    }

    @Test
    @DisplayName("updateToolConfig 应调用 port 更新状态")
    void updateToolConfig() {
        mcpStatusService.updateToolConfig("analyze_lineage", false);

        verify(mcpToolPort).updateToolEnabled("analyze_lineage", false);
    }

    @Test
    @DisplayName("recordToolCall 应调用 port 记录调用")
    void recordToolCall() {
        mcpStatusService.recordToolCall("analyze_lineage");

        verify(mcpToolPort).recordToolCall("analyze_lineage");
    }
}
