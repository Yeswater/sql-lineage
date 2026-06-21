package com.wateryes.sqllineage.domain.ai.port;

import com.wateryes.sqllineage.domain.ai.model.SchemaSuggestion;

/**
 * AI 智能建模端口——定义 AI 推断未知表 schema 的契约
 *
 * @author wateryes
 */
public interface AiSuggestionPort {

    /**
     * 让 AI 推断未知表的 schema
     *
     * @param tableName       未知表名
     * @param sqlContext      包含该表的原始 SQL 上下文
     * @param knownSchemaJson 已知道的表 schema（JSON 格式，作为 AI 参考）
     * @param ragSection      历史建模 few-shot 片段（可为空）
     * @return AI 建议的 Schema（含列名、类型、主外键）
     */
    SchemaSuggestion suggestSchema(String tableName, String sqlContext,
                                   String knownSchemaJson, String ragSection);
}
