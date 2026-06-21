package com.wateryes.sqllineage.domain.lineage.model;

/**
 * 血缘分析模式
 */
public enum AnalyzeMode {

    /** 混合：解析器与 AI 融合 */
    HYBRID,

    /** 仅解析器 / Sidecar */
    PARSER_ONLY,

    /** 仅大模型 */
    AI_ONLY,

    /** 自动：按 SQL 复杂度规则路由 */
    AUTO;

    /**
     * 从配置字符串解析分析模式
     *
     * @param value 配置值
     * @return 分析模式；无法识别时返回 HYBRID
     */
    public static AnalyzeMode fromConfig(String value) {
        if (value == null || value.isBlank()) {
            return HYBRID;
        }
        try {
            return AnalyzeMode.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return HYBRID;
        }
    }
}
