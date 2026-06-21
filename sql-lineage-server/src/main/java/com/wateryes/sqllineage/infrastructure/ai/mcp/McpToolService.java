package com.wateryes.sqllineage.infrastructure.ai.mcp;

import com.wateryes.sqllineage.application.ai.mcp.McpStatusService;
import com.wateryes.sqllineage.application.lineage.LineageToolUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * MCP Tool 服务——对接 Application 层真实 UseCase
 */
@Component
public class McpToolService {

    private static final Logger log = LoggerFactory.getLogger(McpToolService.class);

    private final McpStatusService mcpStatusService;
    /** 延迟解析，避免 MCP Tool → UseCase → StateGraph → ChatModel 启动循环依赖 */
    private final ObjectProvider<LineageToolUseCase> lineageToolUseCaseProvider;

    public McpToolService(McpStatusService mcpStatusService,
                          ObjectProvider<LineageToolUseCase> lineageToolUseCaseProvider) {
        this.mcpStatusService = mcpStatusService;
        this.lineageToolUseCaseProvider = lineageToolUseCaseProvider;
    }

    private LineageToolUseCase lineageToolUseCase() {
        return lineageToolUseCaseProvider.getObject();
    }

    @Tool(description = "分析 SQL 语句的血缘关系，返回 taskId 与摘要")
    public String analyzeLineage(
            @ToolParam(description = "要分析的 SQL 语句") String sql,
            @ToolParam(description = "SQL 方言，如 postgres/mysql/spark，默认 postgres", required = false) String dialect) {
        if (!mcpStatusService.isToolEnabled("analyze_lineage")) {
            return "{\"error\":\"Tool analyze_lineage 已禁用\"}";
        }
        mcpStatusService.recordToolCall("analyze_lineage");
        log.info("MCP Tool 调用: analyze_lineage, dialect={}", dialect);
        LineageToolUseCase useCase = lineageToolUseCase();
        String taskId = useCase.analyzeLineage(sql, dialect);
        return useCase.toJson(java.util.Map.of(
                "taskId", taskId,
                "message", "分析已提交，请通过 taskId 或血缘列表查看结果"));
    }

    @Tool(description = "按表名查询已有的血缘分析记录")
    public String queryLineage(
            @ToolParam(description = "要查询的表名") String tableName,
            @ToolParam(description = "页码，默认 1", required = false) Integer page,
            @ToolParam(description = "每页条数，默认 20", required = false) Integer size) {
        if (!mcpStatusService.isToolEnabled("query_lineage")) {
            return "{\"error\":\"Tool query_lineage 已禁用\"}";
        }
        mcpStatusService.recordToolCall("query_lineage");
        int p = page != null ? page : 1;
        int s = size != null ? size : 20;
        log.info("MCP Tool 调用: query_lineage, table={}, page={}, size={}", tableName, p, s);
        LineageToolUseCase useCase = lineageToolUseCase();
        return useCase.toJson(useCase.queryLineageByTable(tableName, p, s));
    }

    @Tool(description = "分析修改指定表会影响到哪些下游表")
    public String impactAnalysis(
            @ToolParam(description = "要分析的表名") String tableName,
            @ToolParam(description = "分析深度，默认 10", required = false) Integer depth) {
        if (!mcpStatusService.isToolEnabled("impact_analysis")) {
            return "{\"error\":\"Tool impact_analysis 已禁用\"}";
        }
        mcpStatusService.recordToolCall("impact_analysis");
        int d = depth != null ? depth : 10;
        log.info("MCP Tool 调用: impact_analysis, table={}, depth={}", tableName, d);
        LineageToolUseCase useCase = lineageToolUseCase();
        return useCase.toJson(useCase.impactAnalysis(tableName, d));
    }

    @Tool(description = "查询指定表的数据来源于哪些上游表")
    public String traceAnalysis(
            @ToolParam(description = "要分析的表名") String tableName,
            @ToolParam(description = "分析深度，默认 10", required = false) Integer depth) {
        if (!mcpStatusService.isToolEnabled("trace_analysis")) {
            return "{\"error\":\"Tool trace_analysis 已禁用\"}";
        }
        mcpStatusService.recordToolCall("trace_analysis");
        int d = depth != null ? depth : 10;
        log.info("MCP Tool 调用: trace_analysis, table={}, depth={}", tableName, d);
        LineageToolUseCase useCase = lineageToolUseCase();
        return useCase.toJson(useCase.traceAnalysis(tableName, d));
    }
}
