package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.domain.lineage.model.ConfidenceLevel;

/**
 * 血缘关系置信度可解释文案生成（静态规则，非 LLM）
 */
public final class LineageExplainSupport {

    private LineageExplainSupport() {
    }

    /**
     * 根据置信度与解析来源生成人类可读说明
     *
     * @param confidence  置信度枚举名
     * @param parseSource 解析来源 parser/ai/hybrid
     * @param relationType 关系类型
     * @return 说明摘要
     */
    public static String buildExplainSummary(String confidence, String parseSource, String relationType) {
        String conf = confidence != null ? confidence : ConfidenceLevel.PARSER_MEDIUM.name();
        String source = parseSource != null ? parseSource : "unknown";
        String rel = relationType != null ? relationType : "unknown";

        if (ConfidenceLevel.CONFLICT.name().equals(conf)) {
            return "解析器与 AI 对该字段映射不一致（关系类型 " + rel + "），需人工审核";
        }
        if (ConfidenceLevel.HYBRID.name().equals(conf)) {
            return "解析器与 AI 结果一致，融合为 HYBRID（" + rel + "）";
        }
        if (source.contains("parser") || conf.startsWith("PARSER")) {
            return "由 SQL 解析引擎/Sidecar 提取（" + conf + "，" + rel + "）";
        }
        if (source.contains("ai") || conf.startsWith("AI")) {
            return "由大模型推断（" + conf + "，" + rel + "）；建议结合 Parser 结果交叉验证";
        }
        return "置信度 " + conf + "，来源 " + source + "，关系 " + rel;
    }
}
