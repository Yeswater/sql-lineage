package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.application.metadata.MetadataUseCase;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 节点 3：提取表名
 * <p>
 * 从原始 SQL 中提取所有涉及的表名（源表和目标表），
 * 为后续的元数据查询和上下文构建做准备。
 *
 * @author wateryes
 */
@Component
public class ExtractTablesNode extends AbstractGraphNode {

    private final MetadataUseCase metadataService;

    @Autowired
    public ExtractTablesNode(AnalysisFlowNodeService flowNodeService,
                             MetadataUseCase metadataService) {
        super("extract_tables", "提取表名", flowNodeService, 3);
        this.metadataService = metadataService;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        String sqlText = state.getSqlText();
        if (sqlText == null || sqlText.isBlank()) {
            updates.put("skipped", true);
            updates.put("skipReason", "SQL 为空，无法提取表名");
            return updates;
        }

        // 使用 MetadataUseCase 提取表名
        Set<String> tableNames = metadataService.extractTableNames(sqlText);
        updates.put("tableNames", tableNames);

        return updates;
    }

    @Override
    @SuppressWarnings("unchecked")
    protected String buildOutputSummary(Map<String, Object> result) {
        Map<String, Object> output = new LinkedHashMap<>();
        Object tables = result.get("tableNames");
        if (tables instanceof Set<?> set) {
            output.put("tableCount", set.size());
            output.put("tableNames", set.stream().limit(20).toList());
        } else {
            output.put("tableCount", 0);
            output.put("message", "未提取到表名");
        }
        return buildOutputLog(output);
    }
}
