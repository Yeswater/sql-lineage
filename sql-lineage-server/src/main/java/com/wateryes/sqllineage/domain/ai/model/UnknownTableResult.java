package com.wateryes.sqllineage.domain.ai.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 未知表识别结果——描述某次分析中发现的未知表及 AI 的 schema 建议
 *
 * @author wateryes
 */
public class UnknownTableResult {

    /** 在 ingested_table 中已找到的表名列表 */
    private List<String> knownTables;

    /** 不在 ingested_table 中的未知表名列表 */
    private List<String> unknownTables;

    /** AI 为每个未知表生成的 schema 建议 */
    private List<SchemaSuggestion> suggestions;

    /** 仅在数据源 table_metadata 中存在、未入 ingested_table 的表（提示用） */
    private List<String> metadataOnlyTables;

    /** 是否来自 ai_suggestion_log 缓存（未调用 AI） */
    private Boolean cached;

    /** 上次 AI 建模时间（缓存记录的最新 gmt_create） */
    private LocalDateTime lastModeledAt;

    public UnknownTableResult() {}

    public UnknownTableResult(List<String> knownTables, List<String> unknownTables,
                               List<SchemaSuggestion> suggestions) {
        this.knownTables = knownTables;
        this.unknownTables = unknownTables;
        this.suggestions = suggestions;
    }

    public List<String> getKnownTables() { return knownTables; }
    public void setKnownTables(List<String> knownTables) { this.knownTables = knownTables; }
    public List<String> getUnknownTables() { return unknownTables; }
    public void setUnknownTables(List<String> unknownTables) { this.unknownTables = unknownTables; }
    public List<SchemaSuggestion> getSuggestions() { return suggestions; }
    public void setSuggestions(List<SchemaSuggestion> suggestions) { this.suggestions = suggestions; }
    public List<String> getMetadataOnlyTables() { return metadataOnlyTables; }
    public void setMetadataOnlyTables(List<String> metadataOnlyTables) { this.metadataOnlyTables = metadataOnlyTables; }
    public Boolean getCached() { return cached; }
    public void setCached(Boolean cached) { this.cached = cached; }
    public LocalDateTime getLastModeledAt() { return lastModeledAt; }
    public void setLastModeledAt(LocalDateTime lastModeledAt) { this.lastModeledAt = lastModeledAt; }
}
