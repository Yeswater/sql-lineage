package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AutoFixLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AutoFixLogMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisFlowNodeMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.AiQualityMetricsVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * AI 质量指标聚合服务
 */
@Service
public class AiQualityMetricsService {

    private final LineageAnalysisMapper analysisMapper;
    private final AutoFixLogMapper autoFixLogMapper;
    private final AnalysisFlowNodeMapper flowNodeMapper;

    public AiQualityMetricsService(LineageAnalysisMapper analysisMapper,
                                   AutoFixLogMapper autoFixLogMapper,
                                   AnalysisFlowNodeMapper flowNodeMapper) {
        this.analysisMapper = analysisMapper;
        this.autoFixLogMapper = autoFixLogMapper;
        this.flowNodeMapper = flowNodeMapper;
    }

    /**
     * 聚合 AI 质量看板指标
     */
    public AiQualityMetricsVO getMetrics() {
        List<LineageAnalysisEntity> analyses = analysisMapper.selectListByOrderByCreatedAtDesc();
        if (analyses == null) {
            analyses = List.of();
        }

        int total = analyses.size();
        long conflictCount = analyses.stream().filter(a -> "CONFLICT".equals(a.getConfidence())).count();
        long hybridCount = analyses.stream().filter(a -> "HYBRID".equals(a.getConfidence())).count();
        long failedCount = analyses.stream().filter(a -> "FAILED".equals(a.getFlowState())).count();

        double conflictRate = total > 0 ? (double) conflictCount / total : 0.0;
        double hybridRate = total > 0 ? (double) hybridCount / total : 0.0;
        double failureRate = total > 0 ? (double) failedCount / total : 0.0;

        List<AutoFixLogEntity> fixLogs = autoFixLogMapper.selectList(new LambdaQueryWrapper<>());
        long applied = fixLogs.stream().filter(l -> "APPLIED".equals(l.getFixAction())).count();
        long rejected = fixLogs.stream().filter(l -> "REJECTED".equals(l.getFixAction())).count();
        long pending = fixLogs.stream().filter(l -> "PENDING".equals(l.getFixAction())).count();
        long reviewed = applied + rejected;
        double adoptionRate = reviewed > 0 ? (double) applied / reviewed : 0.0;

        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        long todayAiCalls = flowNodeMapper.selectList(
                        new LambdaQueryWrapper<AnalysisFlowNodeEntity>()
                                .eq(AnalysisFlowNodeEntity::getNodeName, "ai_analyze")
                                .ge(AnalysisFlowNodeEntity::getCreatedAt, todayStart))
                .size();

        List<Long> aiDurations = new ArrayList<>();
        for (AnalysisFlowNodeEntity node : flowNodeMapper.selectList(
                new LambdaQueryWrapper<AnalysisFlowNodeEntity>()
                        .eq(AnalysisFlowNodeEntity::getNodeName, "ai_analyze")
                        .isNotNull(AnalysisFlowNodeEntity::getDurationMs))) {
            if (node.getDurationMs() != null && node.getDurationMs() > 0) {
                aiDurations.add(node.getDurationMs());
            }
        }
        long p95LatencyMs = percentile(aiDurations, 95);
        double avgLatencyMs = aiDurations.isEmpty() ? 0.0
                : aiDurations.stream().mapToLong(Long::longValue).average().orElse(0.0);

        return AiQualityMetricsVO.builder()
                .totalAnalyses(total)
                .conflictCount(conflictCount)
                .conflictRate(conflictRate)
                .hybridCount(hybridCount)
                .hybridRate(hybridRate)
                .failureCount(failedCount)
                .failureRate(failureRate)
                .pendingConflictReviews(pending)
                .fixAppliedCount(applied)
                .fixRejectedCount(rejected)
                .adoptionRate(adoptionRate)
                .todayAiCallCount(todayAiCalls)
                .avgAiLatencyMs(avgLatencyMs)
                .p95AiLatencyMs(p95LatencyMs)
                .build();
    }

    private static long percentile(List<Long> values, int p) {
        if (values == null || values.isEmpty()) {
            return 0L;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int index = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index);
    }
}
