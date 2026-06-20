package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 节点 1：SQL 规范化
 * <p>
 * 对原始 SQL 进行规范化处理（去除注释、标准化空格、统一关键字大小写），
 * 并计算规范化后的 MD5 值（用于去重）。
 *
 * @author wateryes
 */
@Component
public class NormalizeSqlNode extends AbstractGraphNode {

    @Autowired
    public NormalizeSqlNode(AnalysisFlowNodeService flowNodeService) {
        super("normalize_sql", "SQL 规范化", flowNodeService, 1);
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        String sqlText = state.getSqlText();
        if (sqlText == null || sqlText.isBlank()) {
            updates.put("skipped", true);
            updates.put("skipReason", "SQL 内容为空，跳过分析");
            return updates;
        }

        // SQL 规范化并计算 MD5
        SqlNormalizer.NormalizedSql normalized = SqlNormalizer.normalizeAndHash(sqlText);

        // 检查规范化后是否为空
        if (normalized.normalized() == null || normalized.normalized().isBlank()) {
            updates.put("skipped", true);
            updates.put("skipReason", "SQL 规范化后内容为空，跳过分析");
            return updates;
        }

        updates.put("normalizedSql", normalized.normalized());
        updates.put("sqlMd5", normalized.md5());
        updates.put("sqlText", sqlText); // 保持原始 SQL

        return updates;
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("sqlMd5", result.get("sqlMd5"));
        String normalized = (String) result.get("normalizedSql");
        output.put("normalizedSqlChars", normalized != null ? normalized.length() : 0);
        output.put("normalizedSqlPreview", truncate(normalized, 200));
        return buildOutputLog(output);
    }
}
