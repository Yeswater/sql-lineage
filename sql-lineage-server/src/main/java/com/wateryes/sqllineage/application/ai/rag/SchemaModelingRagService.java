package com.wateryes.sqllineage.application.ai.rag;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.infrastructure.persistence.entity.SchemaModelingRagEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.SchemaModelingRagMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Schema 建模 RAG 服务——记录用户反馈并在建模时注入 few-shot 案例
 */
@Service
public class SchemaModelingRagService {

    private static final Logger log = LoggerFactory.getLogger(SchemaModelingRagService.class);

    private static final int TOP_K = 3;

    /** 已确认可直接参考 */
    private static final List<String> POSITIVE_OUTCOMES = List.of("CONFIRMED", "CORRECTED");

    private final SchemaModelingRagMapper ragMapper;
    private final PromptRegistryService promptRegistryService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SchemaModelingRagService(SchemaModelingRagMapper ragMapper,
                                    PromptRegistryService promptRegistryService) {
        this.ragMapper = ragMapper;
        this.promptRegistryService = promptRegistryService;
    }

    /**
     * 记录用户对某表建模结果的反馈
     *
     * @param analysisId   分析 ID
     * @param tableName    表名
     * @param sqlText      原始 SQL
     * @param sourceTables 涉及表名集合
     * @param schemaJson   schema JSON
     * @param outcome      CONFIRMED / IGNORED / CORRECTED
     */
    public void recordOutcome(Long analysisId, String tableName, String sqlText,
                              Set<String> sourceTables, String schemaJson, String outcome) {
        try {
            String sourceTablesJson = objectMapper.writeValueAsString(
                    sourceTables != null ? sourceTables : Set.of());
            SchemaModelingRagEntity entity = SchemaModelingRagEntity.builder()
                    .analysisId(analysisId)
                    .tableName(tableName)
                    .sqlMd5(SqlNormalizer.md5(sqlText))
                    .schemaJson(schemaJson != null ? schemaJson : "{}")
                    .outcome(outcome)
                    .sourceTables(sourceTablesJson)
                    .build();
            ragMapper.insert(entity);
            log.info("Schema RAG 已记录: table={}, outcome={}", tableName, outcome);
        } catch (Exception e) {
            log.warn("Schema RAG 写入失败: {}", e.getMessage());
        }
    }

    /**
     * 检索相似历史建模案例并组装 few-shot 片段
     *
     * @param tableName  当前未知表名
     * @param sqlText    当前 SQL
     * @param tableNames SQL 涉及表名
     * @return few-shot 文本；无匹配时返回空字符串
     */
    public String buildFewShotSection(String tableName, String sqlText, Set<String> tableNames) {
        List<ScoredRagCase> cases = retrieveSimilar(tableName, sqlText, tableNames);
        if (cases.isEmpty()) {
            return "";
        }
        log.info("Schema RAG 引用相似建模案例 {} 条", cases.size());
        StringBuilder sb = new StringBuilder(promptRegistryService.getPrompt(PromptKey.SCHEMA_RAG_FEWSHOT));
        sb.append("\n");
        int idx = 1;
        for (ScoredRagCase c : cases) {
            sb.append(idx++).append(". 表名: ").append(c.entity().getTableName())
                    .append(" | 结果: ").append(c.entity().getOutcome())
                    .append(" | 相似度: ").append(String.format("%.2f", c.score()))
                    .append("\n   schema: ").append(truncate(c.entity().getSchemaJson(), 500))
                    .append("\n");
        }
        return sb.toString();
    }

    private List<ScoredRagCase> retrieveSimilar(String tableName, String sqlText, Set<String> tableNames) {
        String md5 = SqlNormalizer.md5(sqlText);
        List<SchemaModelingRagEntity> all = ragMapper.selectList(
                new LambdaQueryWrapper<SchemaModelingRagEntity>()
                        .in(SchemaModelingRagEntity::getOutcome, POSITIVE_OUTCOMES)
                        .orderByDesc(SchemaModelingRagEntity::getGmtCreate)
                        .last("LIMIT 200"));
        if (all == null || all.isEmpty()) {
            return List.of();
        }

        Set<String> currentTables = tableNames != null ? tableNames : Set.of();
        List<ScoredRagCase> scored = new ArrayList<>();

        for (SchemaModelingRagEntity entity : all) {
            double score = 0.0;
            if (tableName != null && tableName.equalsIgnoreCase(entity.getTableName())) {
                score += 0.5;
            }
            if (md5 != null && md5.equals(entity.getSqlMd5())) {
                score = Math.max(score, 1.0);
            } else {
                Set<String> histTables = parseSourceTables(entity.getSourceTables());
                score += jaccard(currentTables, histTables) * 0.5;
            }
            if (score <= 0.05) {
                continue;
            }
            scored.add(new ScoredRagCase(entity, score));
        }

        return scored.stream()
                .sorted(Comparator.comparingDouble(ScoredRagCase::score).reversed())
                .limit(TOP_K)
                .toList();
    }

    private Set<String> parseSourceTables(String json) {
        if (json == null || json.isBlank()) {
            return Set.of();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<>() {});
            return new HashSet<>(list);
        } catch (Exception e) {
            return Set.of();
        }
    }

    private static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Set<String> intersection = new HashSet<>(a);
        intersection.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return union.isEmpty() ? 0.0 : (double) intersection.size() / union.size();
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return "";
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
    }

    private record ScoredRagCase(SchemaModelingRagEntity entity, double score) {
    }
}
