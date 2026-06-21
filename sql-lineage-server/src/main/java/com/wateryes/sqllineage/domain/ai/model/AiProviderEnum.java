package com.wateryes.sqllineage.domain.ai.model;

/**
 * AI 模型提供商枚举
 */
public enum AiProviderEnum {

    /** OpenAI 兼容协议 */
    OPENAI_COMPAT;

    /**
     * 从字符串解析提供商
     *
     * @param value 提供商值
     * @return 提供商枚举；无法识别时返回 OPENAI_COMPAT
     */
    public static AiProviderEnum fromValue(String value) {
        if (value == null || value.isBlank()) {
            return OPENAI_COMPAT;
        }
        try {
            return AiProviderEnum.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return OPENAI_COMPAT;
        }
    }
}
