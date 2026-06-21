package com.wateryes.sqllineage.application.ai.suggestion;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.ai.rag.SchemaModelingRagService;
import com.wateryes.sqllineage.application.metadata.KnownTableResolver;
import com.wateryes.sqllineage.application.metadata.MetadataUseCase;
import com.wateryes.sqllineage.domain.ai.model.SchemaSuggestion;
import com.wateryes.sqllineage.domain.ai.model.UnknownTableResult;
import com.wateryes.sqllineage.domain.ai.port.AiSuggestionPort;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiSuggestionLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiSuggestionLogMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 智能表识别与自动建模用例
 * <p>
 * 职责：
 * 1. 识别 SQL 中的未知表（不在 ingested_table / table_metadata 中的表）
 * 2. 调用 AI 推断未知表的 schema（或读取缓存）
 * 3. 用户确认后创建基线元数据并写入 Schema RAG
 */
@Service
public class SchemaSuggestionUseCase {

    private static final Logger log = LoggerFactory.getLogger(SchemaSuggestionUseCase.class);

    private static final String STATUS_PENDING = "PENDING";

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private IngestedTableMapper ingestedTableMapper;

    @Autowired
    private AiSuggestionLogMapper suggestionLogMapper;

    @Autowired
    private AiSuggestionPort aiSuggestionPort;

    @Autowired
    private SchemaSuggestionValidator schemaSuggestionValidator;

    @Autowired
    private MetadataUseCase metadataUseCase;

    @Autowired
    private KnownTableResolver knownTableResolver;

    @Autowired
    private SchemaModelingRagService schemaModelingRagService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 对指定分析记录执行智能表识别
     *
     * @param analysisId 分析记录 ID
     * @param force      true 时强制调用 AI；false 时优先读 PENDING 缓存
     * @return 未知表及 schema 建议
     */
    public UnknownTableResult suggestSchema(Long analysisId, boolean force) {
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            throw new IllegalArgumentException("分析记录不存在: " + analysisId);
        }

        TableClassification classified = classifyTables(analysis.getOriginalSql());
        if (classified.unknownTables.isEmpty()) {
            UnknownTableResult empty = buildBaseResult(classified);
            empty.setCached(false);
            return empty;
        }

        if (!force) {
            UnknownTableResult cached = getCachedResult(analysisId, classified);
            if (cached != null) {
                return cached;
            }
            UnknownTableResult idle = buildBaseResult(classified);
            idle.setSuggestions(Collections.emptyList());
            idle.setCached(false);
            return idle;
        }

        clearPendingLogs(analysisId);

        String sqlText = analysis.getOriginalSql();
        String knownSchemaJson = buildKnownSchemaJson(classified.knownTables);
        Set<String> tablesInSql = metadataUseCase.extractTableNames(sqlText);

        List<SchemaSuggestion> suggestions = new ArrayList<>();
        LocalDateTime lastModeledAt = null;
        for (String unknown : classified.unknownTables) {
            String tableRag = schemaModelingRagService.buildFewShotSection(unknown, sqlText, tablesInSql);
            SchemaSuggestion suggestion = aiSuggestionPort.suggestSchema(
                    unknown, sqlText, knownSchemaJson, tableRag);
            schemaSuggestionValidator.validate(analysisId, suggestion);
            suggestions.add(suggestion);

            try {
                AiSuggestionLogEntity logEntity = AiSuggestionLogEntity.builder()
                        .analysisId(analysisId)
                        .tableName(unknown)
                        .suggestedSchemaJson(objectMapper.writeValueAsString(suggestion))
                        .status(STATUS_PENDING)
                        .build();
                suggestionLogMapper.insert(logEntity);
                if (logEntity.getGmtCreate() != null) {
                    lastModeledAt = logEntity.getGmtCreate();
                }
            } catch (Exception e) {
                log.warn("持久化 AI 建议日志失败: {}", e.getMessage());
            }
        }

        UnknownTableResult result = buildBaseResult(classified);
        result.setSuggestions(suggestions);
        result.setCached(false);
        result.setLastModeledAt(lastModeledAt != null ? lastModeledAt : LocalDateTime.now());
        return result;
    }

    /**
     * 从 ai_suggestion_log 读取 PENDING 缓存并组装结果
     */
    public UnknownTableResult getCachedResult(Long analysisId, TableClassification classified) {
        List<AiSuggestionLogEntity> logs = suggestionLogMapper.selectByAnalysisIdAndStatus(
                analysisId, STATUS_PENDING);
        if (logs == null || logs.isEmpty()) {
            return null;
        }

        Map<String, AiSuggestionLogEntity> latestByTable = new HashMap<>();
        LocalDateTime lastModeledAt = null;
        for (AiSuggestionLogEntity logEntity : logs) {
            if (!classified.unknownTables.contains(logEntity.getTableName())) {
                continue;
            }
            latestByTable.putIfAbsent(logEntity.getTableName(), logEntity);
            if (logEntity.getGmtCreate() != null
                    && (lastModeledAt == null || logEntity.getGmtCreate().isAfter(lastModeledAt))) {
                lastModeledAt = logEntity.getGmtCreate();
            }
        }
        if (latestByTable.isEmpty()) {
            return null;
        }

        List<SchemaSuggestion> suggestions = new ArrayList<>();
        for (String unknown : classified.unknownTables) {
            AiSuggestionLogEntity logEntity = latestByTable.get(unknown);
            if (logEntity == null || logEntity.getSuggestedSchemaJson() == null) {
                continue;
            }
            try {
                SchemaSuggestion suggestion = objectMapper.readValue(
                        logEntity.getSuggestedSchemaJson(), SchemaSuggestion.class);
                suggestions.add(suggestion);
            } catch (Exception e) {
                log.warn("反序列化缓存 schema 失败: {}", e.getMessage());
            }
        }
        if (suggestions.isEmpty()) {
            return null;
        }

        UnknownTableResult result = buildBaseResult(classified);
        result.setSuggestions(suggestions);
        result.setCached(true);
        result.setLastModeledAt(lastModeledAt);
        return result;
    }

    /**
     * 用户确认 schema 建议——创建 ingested_table 记录并写入 RAG
     */
    @Transactional
    public void confirmSchema(Long analysisId, String tableName, String schemaJson) {
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            throw new IllegalArgumentException("分析记录不存在: " + analysisId);
        }

        IngestedTableEntity entity = IngestedTableEntity.builder()
                .tableName(tableName)
                .columns(schemaJson)
                .source("AI 智能建模")
                .build();
        ingestedTableMapper.insert(entity);

        String outcome = resolveConfirmOutcome(analysisId, tableName, schemaJson);
        Set<String> tablesInSql = metadataUseCase.extractTableNames(analysis.getOriginalSql());
        schemaModelingRagService.recordOutcome(
                analysisId, tableName, analysis.getOriginalSql(), tablesInSql, schemaJson, outcome);

        updateLogStatus(analysisId, tableName, "CONFIRMED");
    }

    /**
     * 忽略某个未知表的 schema 建议并写入 RAG
     */
    @Transactional
    public void ignoreSchema(Long analysisId, String tableName) {
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            throw new IllegalArgumentException("分析记录不存在: " + analysisId);
        }

        Set<String> tablesInSql = metadataUseCase.extractTableNames(analysis.getOriginalSql());
        schemaModelingRagService.recordOutcome(
                analysisId, tableName, analysis.getOriginalSql(), tablesInSql, "{}", "IGNORED");

        updateLogStatus(analysisId, tableName, "IGNORED");
    }

    private void updateLogStatus(Long analysisId, String tableName, String status) {
        List<AiSuggestionLogEntity> logs = suggestionLogMapper.selectList(
                new LambdaQueryWrapper<AiSuggestionLogEntity>()
                        .eq(AiSuggestionLogEntity::getAnalysisId, analysisId)
                        .eq(AiSuggestionLogEntity::getTableName, tableName));
        for (AiSuggestionLogEntity logEntity : logs) {
            logEntity.setStatus(status);
            suggestionLogMapper.updateById(logEntity);
        }
    }

    private String resolveConfirmOutcome(Long analysisId, String tableName, String schemaJson) {
        List<AiSuggestionLogEntity> logs = suggestionLogMapper.selectList(
                new LambdaQueryWrapper<AiSuggestionLogEntity>()
                        .eq(AiSuggestionLogEntity::getAnalysisId, analysisId)
                        .eq(AiSuggestionLogEntity::getTableName, tableName)
                        .eq(AiSuggestionLogEntity::getStatus, STATUS_PENDING)
                        .orderByDesc(AiSuggestionLogEntity::getGmtCreate)
                        .last("LIMIT 1"));
        if (logs.isEmpty() || logs.get(0).getSuggestedSchemaJson() == null) {
            return "CONFIRMED";
        }
        try {
            SchemaSuggestion original = objectMapper.readValue(
                    logs.get(0).getSuggestedSchemaJson(), SchemaSuggestion.class);
            String originalColumnsJson = objectMapper.writeValueAsString(original.getColumns());
            return originalColumnsJson.equals(schemaJson) ? "CONFIRMED" : "CORRECTED";
        } catch (Exception e) {
            return "CONFIRMED";
        }
    }

    private void clearPendingLogs(Long analysisId) {
        suggestionLogMapper.delete(
                new LambdaQueryWrapper<AiSuggestionLogEntity>()
                        .eq(AiSuggestionLogEntity::getAnalysisId, analysisId)
                        .eq(AiSuggestionLogEntity::getStatus, STATUS_PENDING));
    }

    private TableClassification classifyTables(String sqlText) {
        Set<String> tablesInSql = metadataUseCase.extractTableNames(sqlText);
        List<String> knownTables = new ArrayList<>();
        List<String> metadataOnlyTables = new ArrayList<>();
        List<String> unknownTables = new ArrayList<>();
        for (String tbl : tablesInSql) {
            if (knownTableResolver.isKnownTable(tbl)) {
                knownTables.add(tbl);
                if (knownTableResolver.isOnlyInDatasourceMetadata(tbl)) {
                    metadataOnlyTables.add(tbl);
                }
            } else {
                unknownTables.add(tbl);
            }
        }
        return new TableClassification(knownTables, metadataOnlyTables, unknownTables);
    }

    private UnknownTableResult buildBaseResult(TableClassification classified) {
        UnknownTableResult result = new UnknownTableResult(
                classified.knownTables, classified.unknownTables, new ArrayList<>());
        result.setMetadataOnlyTables(classified.metadataOnlyTables);
        return result;
    }

    private String buildKnownSchemaJson(List<String> knownTableNames) {
        if (knownTableNames.isEmpty()) {
            return "{}";
        }
        try {
            List<IngestedTableEntity> tables = knownTableNames.stream()
                    .map(ingestedTableMapper::selectByTableName)
                    .flatMap(List::stream)
                    .collect(Collectors.toList());
            return objectMapper.writeValueAsString(tables);
        } catch (Exception e) {
            log.warn("构建已知 schema JSON 失败: {}", e.getMessage());
            return "{}";
        }
    }

    /** 表分类结果 */
    static class TableClassification {
        final List<String> knownTables;
        final List<String> metadataOnlyTables;
        final List<String> unknownTables;

        TableClassification(List<String> knownTables, List<String> metadataOnlyTables,
                            List<String> unknownTables) {
            this.knownTables = knownTables;
            this.metadataOnlyTables = metadataOnlyTables;
            this.unknownTables = unknownTables;
        }
    }
}
