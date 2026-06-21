package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.lineage.graph.LineageStateGraph;
import com.wateryes.sqllineage.application.ai.rag.LineageRagService;
import com.wateryes.sqllineage.application.metadata.ContextMemoryService;
import com.wateryes.sqllineage.application.metadata.MetadataUseCase;
import com.wateryes.sqllineage.domain.lineage.model.TableSchema;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 节点 4：构建上下文
 * <p>
 * 根据提取的表名查询基线元数据（表结构、字段信息），
 * 并结合上下文记忆（历史分析结果）构建 AI 提示词上下文。
 *
 * @author wateryes
 */
@Component
public class BuildContextNode extends AbstractGraphNode {

    private final MetadataUseCase metadataService;

    private final ContextMemoryService contextMemoryService;

    private final LineageRagService lineageRagService;

    @Autowired
    public BuildContextNode(AnalysisFlowNodeService flowNodeService,
                            MetadataUseCase metadataService,
                            ContextMemoryService contextMemoryService,
                            LineageRagService lineageRagService) {
        super("build_context", "构建上下文", flowNodeService, 4);
        this.metadataService = metadataService;
        this.contextMemoryService = contextMemoryService;
        this.lineageRagService = lineageRagService;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        String sqlText = state.getSqlText();

        // 获取表名（从上游节点传递或重新提取）
        @SuppressWarnings("unchecked")
        Set<String> tableNames = (Set<String>) (Object) state.getTableNames();
        if (tableNames == null || tableNames.isEmpty()) {
            tableNames = metadataService.extractTableNames(sqlText);
            updates.put("tableNames", tableNames);
        }

        // 构建上下文提示词：查询基线元数据
        List<TableSchema> contextSchemas = metadataService.buildContextForTables(tableNames);
        String contextPrompt = metadataService.buildContextPrompt(contextSchemas);
        boolean hasSchema = contextSchemas != null && !contextSchemas.isEmpty();

        // 注入上下文记忆（OpenCode 格式）
        String memoryContext = "";
        if (contextMemoryService != null) {
            memoryContext = contextMemoryService.getRelevantContext(sqlText, tableNames);
            if (memoryContext != null && !memoryContext.isBlank() && !memoryContext.equals("{}")) {
                contextPrompt = contextPrompt + "\n\n【历史分析记忆】\n" + memoryContext;
            }
        }

        String fewShot = lineageRagService.buildFewShotSection(sqlText, tableNames);
        if (fewShot != null && !fewShot.isBlank()) {
            contextPrompt = contextPrompt + "\n\n" + fewShot;
        }

        updates.put(LineageStateGraph.KEY_CONTEXT_PROMPT, contextPrompt);
        updates.put(LineageStateGraph.KEY_HAS_SCHEMA, hasSchema);
        if (state.getRouteReason() != null) {
            updates.put("routeReason", state.getRouteReason());
        }
        if (state.getComplexityTier() != null) {
            updates.put("complexityTier", state.getComplexityTier());
        }

        return updates;
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        Map<String, Object> output = new LinkedHashMap<>();
        String ctx = (String) result.get("contextPrompt");
        output.put("contextChars", ctx != null ? ctx.length() : 0);
        output.put("hasSchema", result.get("hasSchema"));
        output.put("contextPreview", truncate(ctx, 300));
        if (result.get("routeReason") != null) {
            output.put("routeReason", result.get("routeReason"));
        }
        if (result.get("complexityTier") != null) {
            output.put("complexityTier", result.get("complexityTier"));
        }
        return buildOutputLog(output);
    }
}
