package com.wateryes.sqllineage.domain.ai.model;

/**
 * AI 使用场景枚举
 */
public enum AiScenarioEnum {

    /** 血缘分析 */
    ANALYZE,

    /** 智能对话 */
    CHAT,

    /** 智能建模建议 */
    SCHEMA_SUGGEST,

    /** 自动修复 */
    AUTO_FIX;

    /**
     * 从字符串解析场景
     *
     * @param value 场景值
     * @return 场景枚举；无法识别时返回 ANALYZE
     */
    public static AiScenarioEnum fromValue(String value) {
        if (value == null || value.isBlank()) {
            return ANALYZE;
        }
        try {
            return AiScenarioEnum.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ANALYZE;
        }
    }
}
