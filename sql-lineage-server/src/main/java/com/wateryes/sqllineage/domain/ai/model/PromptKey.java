package com.wateryes.sqllineage.domain.ai.model;

/**
 * AI Prompt 配置键
 */
public enum PromptKey {

    /** 血缘分析 system prompt */
    AI_ANALYZE("prompt_ai_analyze", "v1"),

    /** 自动修复 CONFLICT 诊断 prompt */
    AUTO_FIX("prompt_auto_fix", "v1"),

    /** Schema 推断 prompt */
    SCHEMA_SUGGEST("prompt_schema_suggest", "v1"),

    /** 智能对话 system prompt */
    LINEAGE_CHAT("prompt_lineage_chat", "v1"),

    /** RAG few-shot 模板段 */
    RAG_FEWSHOT("prompt_rag_fewshot", "v1"),

    /** Schema 建模 RAG few-shot 模板段 */
    SCHEMA_RAG_FEWSHOT("prompt_schema_rag_fewshot", "v1"),

    /** 审核 Copilot system prompt */
    AUDIT_COPILOT("prompt_audit_copilot", "v1"),

    /** 血缘影响/溯源叙事 system prompt */
    LINEAGE_NARRATIVE("prompt_lineage_narrative", "v1"),

    /** 双分析对比解读 system prompt */
    COMPARE_INTERPRET("prompt_compare_interpret", "v1"),

    /** 运维/流程 AI 诊断 system prompt */
    OPS_DIAGNOSE("prompt_ops_diagnose", "v1");

    private final String configKey;
    private final String defaultVersion;

    PromptKey(String configKey, String defaultVersion) {
        this.configKey = configKey;
        this.defaultVersion = defaultVersion;
    }

    public String getConfigKey() {
        return configKey;
    }

    public String getDefaultVersion() {
        return defaultVersion;
    }

    public String versionConfigKey() {
        return configKey + "_version";
    }

    /**
     * 按配置键解析 PromptKey
     *
     * @param configKey 配置键
     * @return 枚举值
     */
    public static PromptKey fromConfigKey(String configKey) {
        if (configKey == null || configKey.isBlank()) {
            throw new IllegalArgumentException("prompt key 不能为空");
        }
        for (PromptKey key : values()) {
            if (key.configKey.equals(configKey)) {
                return key;
            }
        }
        throw new IllegalArgumentException("未知 prompt key: " + configKey);
    }
}
