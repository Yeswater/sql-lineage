package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.interfaces.rest.dto.ToolManifestVO;

import java.util.List;
import java.util.Map;

/**
 * Chat Agent 工具清单——与 {@link LineageChatToolService} 保持单一来源
 */
public final class ChatToolCatalog {

    private ChatToolCatalog() {
    }

    /**
     * 返回全部已注册工具定义
     */
    public static List<ToolManifestVO.ToolDefinitionVO> listTools() {
        return List.of(
                ToolManifestVO.ToolDefinitionVO.builder()
                        .name("impactAnalysis")
                        .description("查询指定表的下游影响分析，返回受影响的下游表列表")
                        .parameters(Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "tableName", Map.of("type", "string", "description", "表名"),
                                        "depth", Map.of("type", "integer", "description", "最大深度，默认 10")
                                ),
                                "required", List.of("tableName")
                        ))
                        .build(),
                ToolManifestVO.ToolDefinitionVO.builder()
                        .name("traceAnalysis")
                        .description("查询指定表的上游溯源，返回数据来源表列表")
                        .parameters(Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "tableName", Map.of("type", "string", "description", "表名"),
                                        "depth", Map.of("type", "integer", "description", "最大深度，默认 10")
                                ),
                                "required", List.of("tableName")
                        ))
                        .build(),
                ToolManifestVO.ToolDefinitionVO.builder()
                        .name("queryLineageByTable")
                        .description("按表名查询历史血缘分析记录")
                        .parameters(Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "tableName", Map.of("type", "string", "description", "表名"),
                                        "page", Map.of("type", "integer", "description", "页码，默认 1"),
                                        "size", Map.of("type", "integer", "description", "每页条数，默认 10")
                                ),
                                "required", List.of("tableName")
                        ))
                        .build()
        );
    }
}
