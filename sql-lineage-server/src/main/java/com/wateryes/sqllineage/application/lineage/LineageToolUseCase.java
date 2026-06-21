package com.wateryes.sqllineage.application.lineage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.impact.ImpactAnalysisUseCase;
import com.wateryes.sqllineage.application.lineage.trace.TraceAnalysisUseCase;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.LineageBrowseVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 血缘平台 Tool 用例——供 MCP Tool 与 Chat Tool Calling 复用
 */
@Service
public class LineageToolUseCase {

    private static final Logger log = LoggerFactory.getLogger(LineageToolUseCase.class);

    private final SqlLineageOrchestratorService orchestratorService;
    private final LineageQueryService lineageQueryService;
    private final ImpactAnalysisUseCase impactAnalysisUseCase;
    private final TraceAnalysisUseCase traceAnalysisUseCase;
    private final LineageTableNodeMapper tableNodeMapper;
    private final LineageAnalysisMapper analysisMapper;
    private final ObjectMapper objectMapper;

    public LineageToolUseCase(SqlLineageOrchestratorService orchestratorService,
                              LineageQueryService lineageQueryService,
                              ImpactAnalysisUseCase impactAnalysisUseCase,
                              TraceAnalysisUseCase traceAnalysisUseCase,
                              LineageTableNodeMapper tableNodeMapper,
                              LineageAnalysisMapper analysisMapper,
                              ObjectMapper objectMapper) {
        this.orchestratorService = orchestratorService;
        this.lineageQueryService = lineageQueryService;
        this.impactAnalysisUseCase = impactAnalysisUseCase;
        this.traceAnalysisUseCase = traceAnalysisUseCase;
        this.tableNodeMapper = tableNodeMapper;
        this.analysisMapper = analysisMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 分析 SQL 血缘（同步批量入口，返回 taskId）
     */
    public String analyzeLineage(String sql, String dialect) {
        log.info("Tool analyze_lineage: dialect={}", dialect);
        return orchestratorService.batchAnalyze(List.of(sql), "MCP/Chat 单条分析");
    }

    /**
     * 按表名查询历史分析记录摘要
     */
    public LineageToolQueryResult queryLineageByTable(String tableName, int page, int size) {
        List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByTableName(tableName);
        if (nodes == null || nodes.isEmpty()) {
            return new LineageToolQueryResult(tableName, page, size, 0, List.of());
        }

        Set<Long> analysisIds = nodes.stream()
                .map(LineageTableNodeEntity::getAnalysisId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<LineageToolAnalysisSummary> summaries = new ArrayList<>();
        for (Long analysisId : analysisIds) {
            LineageAnalysisEntity entity = analysisMapper.selectById(analysisId);
            if (entity == null) {
                continue;
            }
            summaries.add(new LineageToolAnalysisSummary(
                    entity.getId(),
                    entity.getSummary(),
                    entity.getConfidence(),
                    entity.getAnalyzeMode(),
                    entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : null));
        }
        summaries.sort(Comparator.comparing(LineageToolAnalysisSummary::analysisId).reversed());

        int from = Math.max(0, (page - 1) * size);
        int to = Math.min(summaries.size(), from + size);
        List<LineageToolAnalysisSummary> pageItems = from >= summaries.size()
                ? List.of()
                : summaries.subList(from, to);

        return new LineageToolQueryResult(tableName, page, size, summaries.size(), pageItems);
    }

    /**
     * 下游影响分析
     */
    public ImpactResult impactAnalysis(String tableName, int depth) {
        return impactAnalysisUseCase.analyze(tableName, depth);
    }

    /**
     * 上游溯源分析
     */
    public TraceResult traceAnalysis(String tableName, int depth) {
        return traceAnalysisUseCase.analyze(tableName, depth);
    }

    /**
     * 浏览血缘（上下游）
     */
    public LineageBrowseVO browse(String tableName, String direction, int depth) {
        return lineageQueryService.browse(tableName, direction, depth, null);
    }

    /**
     * 将对象序列化为 JSON 字符串（Tool 返回）
     */
    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            log.warn("Tool 结果 JSON 序列化失败", e);
            return "{\"error\":\"序列化失败\"}";
        }
    }

    public record LineageToolQueryResult(
            String tableName,
            int page,
            int size,
            long total,
            List<LineageToolAnalysisSummary> items) {
    }

    public record LineageToolAnalysisSummary(
            Long analysisId,
            String summary,
            String confidence,
            String analyzeMode,
            String createdAt) {
    }
}
