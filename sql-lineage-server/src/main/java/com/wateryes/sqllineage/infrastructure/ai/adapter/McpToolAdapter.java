package com.wateryes.sqllineage.infrastructure.ai.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.ai.model.McpToolDefinition;
import com.wateryes.sqllineage.domain.ai.port.McpToolPort;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.McpToolConfigEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.McpToolConfigMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * MCP Tool 管理适配器——操作 ai_mcp_config 表
 *
 * @author wateryes
 */
@Component
public class McpToolAdapter implements McpToolPort {

    @Autowired
    private McpToolConfigMapper mcpToolConfigMapper;

    @Override
    public List<McpToolDefinition> findAllTools() {
        List<McpToolConfigEntity> entities = mcpToolConfigMapper.selectList(
                new LambdaQueryWrapper<McpToolConfigEntity>()
                        .orderByAsc(McpToolConfigEntity::getId));
        return entities.stream()
                .map(e -> new McpToolDefinition(
                        e.getToolName(),
                        e.getDescription(),
                        Boolean.TRUE.equals(e.getEnabled()),
                        e.getTodayCallCount() != null ? e.getTodayCallCount() : 0))
                .collect(Collectors.toList());
    }

    @Override
    public void updateToolEnabled(String toolName, boolean enabled) {
        McpToolConfigEntity entity = mcpToolConfigMapper.selectOne(
                new LambdaQueryWrapper<McpToolConfigEntity>()
                        .eq(McpToolConfigEntity::getToolName, toolName));
        if (entity != null) {
            entity.setEnabled(enabled);
            mcpToolConfigMapper.updateById(entity);
        }
    }

    @Override
    public void recordToolCall(String toolName) {
        mcpToolConfigMapper.incrementCallCount(toolName);
    }

    @Override
    public boolean isMcpServerRunning() {
        return true;
    }

    @Override
    public boolean isToolEnabled(String toolName) {
        McpToolConfigEntity entity = mcpToolConfigMapper.selectOne(
                new LambdaQueryWrapper<McpToolConfigEntity>()
                        .eq(McpToolConfigEntity::getToolName, toolName));
        if (entity == null) {
            return true;
        }
        return Boolean.TRUE.equals(entity.getEnabled());
    }
}
