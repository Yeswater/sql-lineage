package com.wateryes.sqllineage.ai.application.suggestion;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.ai.domain.model.SchemaSuggestion;
import com.wateryes.sqllineage.ai.domain.model.UnknownTableResult;
import com.wateryes.sqllineage.ai.domain.port.AiSuggestionPort;
import com.wateryes.sqllineage.ai.infrastructure.persistence.entity.AiSuggestionLogEntity;
import com.wateryes.sqllineage.ai.infrastructure.persistence.mapper.AiSuggestionLogMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 智能表识别与自动建模用例
 * <p>
 * 职责：
 * 1. 识别 SQL 中的未知表（不在 ingested_table 中的表）
 * 2. 调用 AI 推断未知表的 schema
 * 3. 用户确认后创建基线元数据
 *
 * @author wateryes
 */
@Service
public class SchemaSuggestionUseCase {

    private static final Logger log = LoggerFactory.getLogger(SchemaSuggestionUseCase.class);

    /** SQL 表名提取模式 */
    private static final Pattern TABLE_PATTERN = Pattern.compile(
            "(?:FROM|JOIN|INTO|UPDATE|TABLE\\s+IF\\s+NOT\\s+EXISTS|TABLE)\\s+[`\"']?([\\w.]+)[`\"']?",
            Pattern.CASE_INSENSITIVE);

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private IngestedTableMapper ingestedTableMapper;

    @Autowired
    private AiSuggestionLogMapper suggestionLogMapper;

    @Autowired
    private AiSuggestionPort aiSuggestionPort;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 对指定的分析记录执行智能表识别
     *
     * @param analysisId 分析记录 ID
     * @return 发现的未知表及 AI schema 建议
     */
    public UnknownTableResult suggestSchema(Long analysisId) {
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            throw new IllegalArgumentException("分析记录不存在: " + analysisId);
        }

        String sqlText = analysis.getOriginalSql();
        Set<String> tablesInSql = extractTableNames(sqlText);

        // 区分已知表和未知表
        List<String> knownTables = new ArrayList<>();
        List<String> unknownTables = new ArrayList<>();
        for (String tbl : tablesInSql) {
            boolean known = ingestedTableMapper.existsByTableName(tbl);
            if (known) {
                knownTables.add(tbl);
            } else {
                unknownTables.add(tbl);
            }
        }

        if (unknownTables.isEmpty()) {
            return new UnknownTableResult(knownTables, Collections.emptyList(), Collections.emptyList());
        }

        // 构建已知 schema 上下文（JSON）
        String knownSchemaJson = buildKnownSchemaJson(knownTables);

        // 为每个未知表调用 AI 推断
        List<SchemaSuggestion> suggestions = new ArrayList<>();
        for (String unknown : unknownTables) {
            SchemaSuggestion suggestion = aiSuggestionPort.suggestSchema(unknown, sqlText, knownSchemaJson);
            suggestions.add(suggestion);

            // 持久化建议日志
            try {
                AiSuggestionLogEntity logEntity = AiSuggestionLogEntity.builder()
                        .analysisId(analysisId)
                        .tableName(unknown)
                        .suggestedSchemaJson(objectMapper.writeValueAsString(suggestion))
                        .status("PENDING")
                        .build();
                suggestionLogMapper.insert(logEntity);
            } catch (Exception e) {
                log.warn("持久化 AI 建议日志失败: {}", e.getMessage());
            }
        }

        return new UnknownTableResult(knownTables, unknownTables, suggestions);
    }

    /**
     * 用户确认 schema 建议——创建 ingested_table 记录
     *
     * @param analysisId  分析记录 ID
     * @param tableName   表名
     * @param schemaJson  用户（可能编辑后）确认的 schema JSON
     */
    @Transactional
    public void confirmSchema(Long analysisId, String tableName, String schemaJson) {
        // 创建 ingested_table 记录
        IngestedTableEntity entity = IngestedTableEntity.builder()
                .tableName(tableName)
                .columns(schemaJson)
                .source("AI 智能建模")
                .build();
        ingestedTableMapper.insert(entity);

        // 更新建议日志状态
        List<AiSuggestionLogEntity> logs = suggestionLogMapper.selectList(
                new LambdaQueryWrapper<AiSuggestionLogEntity>()
                        .eq(AiSuggestionLogEntity::getAnalysisId, analysisId)
                        .eq(AiSuggestionLogEntity::getTableName, tableName));
        for (AiSuggestionLogEntity logEntity : logs) {
            logEntity.setStatus("CONFIRMED");
            suggestionLogMapper.updateById(logEntity);
        }
    }

    /**
     * 忽略某个未知表的 schema 建议
     *
     * @param analysisId 分析记录 ID
     * @param tableName  表名
     */
    @Transactional
    public void ignoreSchema(Long analysisId, String tableName) {
        List<AiSuggestionLogEntity> logs = suggestionLogMapper.selectList(
                new LambdaQueryWrapper<AiSuggestionLogEntity>()
                        .eq(AiSuggestionLogEntity::getAnalysisId, analysisId)
                        .eq(AiSuggestionLogEntity::getTableName, tableName));
        for (AiSuggestionLogEntity logEntity : logs) {
            logEntity.setStatus("IGNORED");
            suggestionLogMapper.updateById(logEntity);
        }
    }

    // ========== 内部方法 ==========

    /** 从 SQL 文本中提取所有表名 */
    private Set<String> extractTableNames(String sqlText) {
        if (sqlText == null || sqlText.isBlank()) return Collections.emptySet();
        Set<String> tables = new HashSet<>();
        java.util.regex.Matcher m = TABLE_PATTERN.matcher(sqlText);
        while (m.find()) {
            tables.add(m.group(1));
        }
        return tables;
    }

    /** 构建已知表的 schema JSON 字符串 */
    private String buildKnownSchemaJson(List<String> knownTableNames) {
        if (knownTableNames.isEmpty()) return "{}";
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
}
