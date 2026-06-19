package com.wateryes.sqllineage.ai.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.ai.infrastructure.persistence.entity.McpToolConfigEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

/**
 * MCP Tool 配置 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface McpToolConfigMapper extends BaseMapper<McpToolConfigEntity> {

    /** 累计 Tool 调用计数 */
    @Update("UPDATE lineage.ai_mcp_config SET today_call_count = today_call_count + 1 WHERE tool_name = #{toolName}")
    void incrementCallCount(String toolName);
}
