package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.application.lineage.LineageToolUseCase;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Chat Tool Calling 工具集——复用 LineageToolUseCase
 */
@Component
public class LineageChatToolService {

    private final ObjectProvider<LineageToolUseCase> lineageToolUseCaseProvider;
    private final ChatToolCallRecorder chatToolCallRecorder;

    public LineageChatToolService(ObjectProvider<LineageToolUseCase> lineageToolUseCaseProvider,
                                  ChatToolCallRecorder chatToolCallRecorder) {
        this.lineageToolUseCaseProvider = lineageToolUseCaseProvider;
        this.chatToolCallRecorder = chatToolCallRecorder;
    }

    private LineageToolUseCase useCase() {
        return lineageToolUseCaseProvider.getObject();
    }

    @Tool(description = "查询指定表的下游影响分析，返回受影响的下游表列表")
    public String impactAnalysis(
            @ToolParam(description = "表名") String tableName,
            @ToolParam(description = "最大深度，默认 10", required = false) Integer depth) {
        int d = depth != null ? depth : 10;
        String params = "tableName=" + tableName + ", depth=" + d;
        LineageToolUseCase uc = useCase();
        String result = uc.toJson(uc.impactAnalysis(tableName, d));
        chatToolCallRecorder.record("impactAnalysis", params, result);
        return result;
    }

    @Tool(description = "查询指定表的上游溯源，返回数据来源表列表")
    public String traceAnalysis(
            @ToolParam(description = "表名") String tableName,
            @ToolParam(description = "最大深度，默认 10", required = false) Integer depth) {
        int d = depth != null ? depth : 10;
        String params = "tableName=" + tableName + ", depth=" + d;
        LineageToolUseCase uc = useCase();
        String result = uc.toJson(uc.traceAnalysis(tableName, d));
        chatToolCallRecorder.record("traceAnalysis", params, result);
        return result;
    }

    @Tool(description = "按表名查询历史血缘分析记录")
    public String queryLineageByTable(
            @ToolParam(description = "表名") String tableName,
            @ToolParam(description = "页码，默认 1", required = false) Integer page,
            @ToolParam(description = "每页条数，默认 10", required = false) Integer size) {
        int p = page != null ? page : 1;
        int s = size != null ? size : 10;
        String params = "tableName=" + tableName + ", page=" + p + ", size=" + s;
        LineageToolUseCase uc = useCase();
        String result = uc.toJson(uc.queryLineageByTable(tableName, p, s));
        chatToolCallRecorder.record("queryLineageByTable", params, result);
        return result;
    }
}
