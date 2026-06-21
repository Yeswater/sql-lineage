package com.wateryes.sqllineage.domain.ai.model;

/**
 * 知识片段生效范围
 */
public enum KnowledgeScopeEnum {

    /** 智能对话 */
    CHAT,

    /** 血缘分析 */
    LINEAGE,

    /** 审核场景 */
    AUDIT;

    /**
     * 从字符串解析范围
     *
     * @param code 范围码
     * @return 枚举值；无法识别时返回 LINEAGE
     */
    public static KnowledgeScopeEnum fromCode(String code) {
        if (code == null || code.isBlank()) {
            return LINEAGE;
        }
        try {
            return KnowledgeScopeEnum.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return LINEAGE;
        }
    }
}
