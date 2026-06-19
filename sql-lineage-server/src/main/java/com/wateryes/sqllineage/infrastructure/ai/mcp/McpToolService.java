package com.wateryes.sqllineage.infrastructure.ai.mcp;

import com.wateryes.sqllineage.application.ai.mcp.McpStatusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * MCP Tool 服务——定义对外暴露的 MCP 工具方法
 *
 * @author wateryes
 */
public class McpToolService {

    private static final Logger log = LoggerFactory.getLogger(McpToolService.class);

    private final McpStatusService mcpStatusService;

    public McpToolService(McpStatusService mcpStatusService) {
        this.mcpStatusService = mcpStatusService;
    }

    @Tool(description = "分析 SQL 语句的血缘关系，返回源表、目标表和字段级映射")
    public String analyzeLineage(
            @ToolParam(description = "要分析的 SQL 语句") String sql,
            @ToolParam(description = "SQL 方言，如 postgres/mysql/spark，默认 postgres", required = false) String dialect) {
        mcpStatusService.recordToolCall("analyze_lineage");
        log.info("MCP Tool 调用: analyze_lineage, dialect={}", dialect);
        return "Tool invoked: analyze_lineage for SQL: " + sql.substring(0, Math.min(sql.length(), 50));
    }

    @Tool(description = "按表名查询已有的血缘分析记录")
    public String queryLineage(
            @ToolParam(description = "要查询的表名") String tableName,
            @ToolParam(description = "页码，默认 1", required = false) Integer page,
            @ToolParam(description = "每页条数，默认 20", required = false) Integer size) {
        mcpStatusService.recordToolCall("query_lineage");
        int p = page != null ? page : 1;
        int s = size != null ? size : 20;
        log.info("MCP Tool 调用: query_lineage, table={}, page={}, size={}", tableName, p, s);
        return "Tool invoked: query_lineage for table=" + tableName;
    }

    @Tool(description = "分析修改指定表会影响到哪些下游表")
    public String impactAnalysis(
            @ToolParam(description = "要分析的表名") String tableName,
            @ToolParam(description = "分析深度，默认 10", required = false) Integer depth) {
        mcpStatusService.recordToolCall("impact_analysis");
        int d = depth != null ? depth : 10;
        log.info("MCP Tool 调用: impact_analysis, table={}, depth={}", tableName, d);
        return "Tool invoked: impact_analysis for table=" + tableName;
    }

    @Tool(description = "查询指定表的数据来源于哪些上游表")
    public String traceAnalysis(
            @ToolParam(description = "要分析的表名") String tableName,
            @ToolParam(description = "分析深度，默认 10", required = false) Integer depth) {
        mcpStatusService.recordToolCall("trace_analysis");
        int d = depth != null ? depth : 10;
        log.info("MCP Tool 调用: trace_analysis, table={}, depth={}", tableName, d);
        return "Tool invoked: trace_analysis for table=" + tableName;
    }
}
