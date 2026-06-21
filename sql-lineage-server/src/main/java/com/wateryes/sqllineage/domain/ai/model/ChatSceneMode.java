package com.wateryes.sqllineage.domain.ai.model;

/**
 * AI 工作区对话场景模式
 */
public enum ChatSceneMode {

    /** 通用问答 */
    CHAT,

    /** 提交 SQL 分析任务（Composer 分析模式） */
    ANALYZE_SQL,

    /** 上游溯源解读 */
    TRACE,

    /** 下游影响评估 */
    IMPACT,

    /** SQL 审查与优化建议 */
    REVIEW;

    /**
     * 按 code 解析场景模式
     *
     * @param code 场景 code
     * @return 枚举值，未知时返回 CHAT
     */
    public static ChatSceneMode fromCode(String code) {
        if (code == null || code.isBlank()) {
            return CHAT;
        }
        try {
            return ChatSceneMode.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return CHAT;
        }
    }

    /**
     * 追加到 System Prompt 的场景说明
     *
     * @return 场景后缀文本
     */
    public String systemSuffix() {
        return switch (this) {
            case TRACE -> "\n\n【场景：溯源解读】优先调用 traceAnalysis，用中文说明上游数据来源与链路。";
            case IMPACT -> "\n\n【场景：影响评估】优先调用 impactAnalysis，用中文说明下游受影响对象与风险。";
            case REVIEW -> "\n\n【场景：SQL 审查】从可读性、性能、潜在风险角度审查 SQL，给出只读优化建议。";
            case ANALYZE_SQL -> "\n\n【场景：SQL 分析】用户可能粘贴 SQL，请说明如何理解其血缘并可建议提交分析任务。";
            default -> "";
        };
    }
}
