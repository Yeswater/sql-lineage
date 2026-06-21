package com.wateryes.sqllineage.domain.ai.model;

/**
 * 审核 Copilot 建议结论
 */
public enum AuditCopilotSuggestionEnum {

    /** 建议通过 */
    APPROVE,

    /** 建议驳回 */
    REJECT,

    /** 建议人工复核 */
    REVIEW;

    /**
     * 从字符串解析建议结论
     *
     * @param code 建议码
     * @return 枚举值；无法识别时返回 REVIEW
     */
    public static AuditCopilotSuggestionEnum fromCode(String code) {
        if (code == null || code.isBlank()) {
            return REVIEW;
        }
        try {
            return AuditCopilotSuggestionEnum.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return REVIEW;
        }
    }
}
