package com.wateryes.sqllineage.application.ai.rag;

import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 历史分析 RAG 服务——pgvector 不可用时降级为 sql_md5 + 表名 Jaccard
 */
@Service
public class LineageRagService {

    private static final Logger log = LoggerFactory.getLogger(LineageRagService.class);

    private static final int TOP_K = 3;

    private final LineageAnalysisMapper analysisMapper;
    private final LineageTableNodeMapper tableNodeMapper;
    private final LineageRelationMapper relationMapper;
    private final PromptRegistryService promptRegistryService;

    public LineageRagService(LineageAnalysisMapper analysisMapper,
                             LineageTableNodeMapper tableNodeMapper,
                             LineageRelationMapper relationMapper,
                             PromptRegistryService promptRegistryService) {
        this.analysisMapper = analysisMapper;
        this.tableNodeMapper = tableNodeMapper;
        this.relationMapper = relationMapper;
        this.promptRegistryService = promptRegistryService;
    }

    /**
     * 检索相似历史分析并组装 few-shot 片段
     *
     * @param sqlText    当前 SQL
     * @param tableNames 涉及表名
     * @return few-shot 文本；无匹配时返回空字符串
     */
    public String buildFewShotSection(String sqlText, Set<String> tableNames) {
        List<SimilarCase> cases = retrieveSimilar(sqlText, tableNames);
        if (cases.isEmpty()) {
            return "";
        }
        log.info("RAG 引用相似案例 {} 条", cases.size());
        StringBuilder sb = new StringBuilder(promptRegistryService.getPrompt(PromptKey.RAG_FEWSHOT));
        sb.append("\n");
        int idx = 1;
        for (SimilarCase c : cases) {
            sb.append(idx++).append(". SQL 摘要: ").append(nullToEmpty(c.summary()))
                    .append(" | 置信度: ").append(nullToEmpty(c.confidence()))
                    .append(" | 关系数: ").append(c.relationCount())
                    .append(" | 相似度: ").append(String.format("%.2f", c.score()))
                    .append("\n");
        }
        return sb.toString();
    }

    /**
     * 检索 Top-K 相似案例
     */
    public List<SimilarCase> retrieveSimilar(String sqlText, Set<String> tableNames) {
        String md5 = SqlNormalizer.md5(sqlText);
        List<LineageAnalysisEntity> all = analysisMapper.selectListByOrderByCreatedAtDesc();
        if (all == null || all.isEmpty()) {
            return List.of();
        }

        Set<String> currentTables = tableNames != null ? tableNames : Set.of();
        List<ScoredCase> scored = new ArrayList<>();

        for (LineageAnalysisEntity entity : all) {
            if (entity.getOriginalSql() == null) {
                continue;
            }
            double score = 0.0;
            if (md5 != null && md5.equals(entity.getSqlMd5())) {
                score = 1.0;
            } else {
                Set<String> histTables = loadTableNames(entity.getId());
                score = jaccard(currentTables, histTables);
            }
            if (score <= 0.05) {
                continue;
            }
            List<LineageRelationEntity> rels = relationMapper.selectByAnalysisId(entity.getId());
            int relCount = rels != null ? rels.size() : 0;
            scored.add(new ScoredCase(entity, score, relCount));
        }

        return scored.stream()
                .sorted(Comparator.comparingDouble(ScoredCase::score).reversed())
                .limit(TOP_K)
                .map(s -> new SimilarCase(
                        s.entity().getId(),
                        s.entity().getSummary(),
                        s.entity().getConfidence(),
                        s.relationCount(),
                        s.score()))
                .toList();
    }

    private Set<String> loadTableNames(Long analysisId) {
        List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);
        if (nodes == null) {
            return Set.of();
        }
        return nodes.stream()
                .map(LineageTableNodeEntity::getTableName)
                .filter(n -> n != null && !n.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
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

    private static String nullToEmpty(String s) {
        return s != null ? s : "";
    }

    private record ScoredCase(LineageAnalysisEntity entity, double score, int relationCount) {
    }

    public record SimilarCase(Long analysisId, String summary, String confidence, int relationCount, double score) {
    }
}
