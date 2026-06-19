package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.wateryes.sqllineage.domain.ai.model.McpToolDefinition;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.McpToolConfigEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.McpToolConfigMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("McpToolAdapter MCP Tool 适配器测试")
class McpToolAdapterTest {

    @Mock
    private McpToolConfigMapper mcpToolConfigMapper;

    @InjectMocks
    private McpToolAdapter adapter;

    @Captor
    private ArgumentCaptor<McpToolConfigEntity> configCaptor;

    @Test
    @DisplayName("findAllTools 应返回所有 Tool 定义")
    void findAllTools() {
        List<McpToolConfigEntity> entities = List.of(
                McpToolConfigEntity.builder().id(1L).toolName("analyze_lineage")
                        .description("SQL 血缘分析").enabled(true).todayCallCount(10).build(),
                McpToolConfigEntity.builder().id(2L).toolName("query_lineage")
                        .description("查询血缘").enabled(false).todayCallCount(0).build()
        );
        when(mcpToolConfigMapper.selectList(any())).thenReturn(entities);

        List<McpToolDefinition> tools = adapter.findAllTools();

        assertEquals(2, tools.size());
        assertEquals("analyze_lineage", tools.get(0).getToolName());
        assertTrue(tools.get(0).isEnabled());
        assertEquals(10, tools.get(0).getTodayCallCount());
        assertFalse(tools.get(1).isEnabled());
    }

    @Test
    @DisplayName("updateToolEnabled 应更新指定 Tool 的启用状态")
    void updateToolEnabled() {
        McpToolConfigEntity entity = McpToolConfigEntity.builder()
                .id(1L).toolName("analyze_lineage").enabled(true).build();
        when(mcpToolConfigMapper.selectOne(any())).thenReturn(entity);

        adapter.updateToolEnabled("analyze_lineage", false);

        assertEquals(false, entity.getEnabled());
        verify(mcpToolConfigMapper).updateById(entity);
    }

    @Test
    @DisplayName("recordToolCall 应调用 Mapper 的 incrementCallCount")
    void recordToolCall() {
        adapter.recordToolCall("analyze_lineage");

        verify(mcpToolConfigMapper).incrementCallCount("analyze_lineage");
    }

    @Test
    @DisplayName("isMcpServerRunning 应返回 true")
    void isMcpServerRunning() {
        assertTrue(adapter.isMcpServerRunning());
    }
}
