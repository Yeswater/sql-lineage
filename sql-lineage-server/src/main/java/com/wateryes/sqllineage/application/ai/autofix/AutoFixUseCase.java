package com.wateryes.sqllineage.application.ai.autofix;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.ai.model.AutoFixProposal;
import com.wateryes.sqllineage.domain.ai.port.AutoFixPort;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AutoFixLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AutoFixLogMapper;
import com.wateryes.sqllineage.domain.lineage.model.ConfidenceLevel;
import com.wateryes.sqllineage.interfaces.rest.dto.ConflictReviewVO;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AI 自动修复用例
 * <p>
 * 职责：
 * 1. 分页查询 CONFLICT 状态的分析记录
 * 2. AI 诊断根因并生成修复建议
 * 3. 采纳建议（写入 lineage_relation）或拒绝
 *
 * @author wateryes
 */
@Service
public class AutoFixUseCase {

    private static final Logger log = LoggerFactory.getLogger(AutoFixUseCase.class);

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    @Autowired
    private AutoFixLogMapper autoFixLogMapper;

    @Autowired
    private AutoFixPort autoFixPort;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 分页查询 CONFLICT 审核列表（含最新审核状态）
     *
     * @param page      页码
     * @param size      每页条数
     * @param fixAction 审核状态筛选：ALL / PENDING / APPLIED / REJECTED
     * @return 分页结果
     */
    public IPage<ConflictReviewVO> listConflictReviews(int page, int size, String fixAction) {
        List<LineageAnalysisEntity> allConflicts = analysisMapper.selectList(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getConfidence, ConfidenceLevel.CONFLICT.name())
                        .orderByDesc(LineageAnalysisEntity::getCreatedAt));

        List<ConflictReviewVO> filtered = allConflicts.stream()
                .map(this::toConflictReviewVO)
                .filter(vo -> matchesFixAction(vo, fixAction))
                .collect(Collectors.toList());

        int total = filtered.size();
        int fromIndex = Math.max(0, (page - 1) * size);
        int toIndex = Math.min(fromIndex + size, total);
        List<ConflictReviewVO> pageRecords = fromIndex >= total
                ? List.of()
                : filtered.subList(fromIndex, toIndex);

        Page<ConflictReviewVO> result = new Page<>(page, size, total);
        result.setRecords(pageRecords);
        return result;
    }

    /**
     * 分页查询 CONFLICT 状态的分析记录（兼容旧接口）
     */
    public IPage<LineageAnalysisEntity> listConflicts(int page, int size) {
        return analysisMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getConfidence, ConfidenceLevel.CONFLICT.name())
                        .orderByDesc(LineageAnalysisEntity::getCreatedAt));
    }

    private ConflictReviewVO toConflictReviewVO(LineageAnalysisEntity analysis) {
        ConflictReviewVO vo = new ConflictReviewVO();
        vo.setId(analysis.getId());
        vo.setOriginalSql(analysis.getOriginalSql());
        vo.setSummary(analysis.getSummary());
        vo.setConfidence(analysis.getConfidence());
        vo.setSqlType(analysis.getSqlType());
        vo.setTaskId(analysis.getTaskId());
        vo.setCreatedAt(analysis.getCreatedAt());

        List<AutoFixLogEntity> logs = autoFixLogMapper.selectList(
                new LambdaQueryWrapper<AutoFixLogEntity>()
                        .eq(AutoFixLogEntity::getConflictAnalysisId, analysis.getId())
                        .orderByDesc(AutoFixLogEntity::getId)
                        .last("LIMIT 1"));
        vo.setFixAction(logs.isEmpty() ? "PENDING" : logs.get(0).getFixAction());
        return vo;
    }

    private boolean matchesFixAction(ConflictReviewVO vo, String fixAction) {
        if (!StringUtils.hasText(fixAction) || "ALL".equalsIgnoreCase(fixAction)) {
            return true;
        }
        return fixAction.equalsIgnoreCase(vo.getFixAction());
    }

    /**
     * AI 分析指定 CONFLICT 记录并生成修复建议
     *
     * @param conflictAnalysisId CONFLICT 分析记录 ID
     * @return AI 生成的修复建议
     */
    @Transactional
    public AutoFixProposal analyze(Long conflictAnalysisId) {
        LineageAnalysisEntity analysis = analysisMapper.selectById(conflictAnalysisId);
        if (analysis == null) {
            throw new IllegalArgumentException("分析记录不存在: " + conflictAnalysisId);
        }

        String parserJson = analysis.getParserRawJson() != null ? analysis.getParserRawJson() : "{}";
        String aiJson = analysis.getAiRawResponse() != null ? analysis.getAiRawResponse() : "{}";

        AutoFixProposal proposal = autoFixPort.analyzeConflict(
                conflictAnalysisId, analysis.getOriginalSql(), parserJson, aiJson);

        // 持久化修复日志
        try {
            AutoFixLogEntity logEntity = AutoFixLogEntity.builder()
                    .conflictAnalysisId(conflictAnalysisId)
                    .rootCause(proposal.getRootCause())
                    .proposedFixJson(objectMapper.writeValueAsString(proposal.getProposedRelations()))
                    .confidence(BigDecimal.valueOf(proposal.getConfidence()))
                    .fixAction("PENDING")
                    .build();
            autoFixLogMapper.insert(logEntity);
        } catch (Exception e) {
            log.warn("持久化修复日志失败: {}", e.getMessage());
        }

        return proposal;
    }

    /**
     * 采纳修复建议——将 AI 发现的遗漏关系写入 lineage_relation
     *
     * @param conflictAnalysisId CONFLICT 分析记录 ID
     */
    @Transactional
    public void applyFix(Long conflictAnalysisId) {
        List<AutoFixLogEntity> logs = autoFixLogMapper.selectList(
                new LambdaQueryWrapper<AutoFixLogEntity>()
                        .eq(AutoFixLogEntity::getConflictAnalysisId, conflictAnalysisId)
                        .eq(AutoFixLogEntity::getFixAction, "PENDING"));
        for (AutoFixLogEntity logEntity : logs) {
            try {
                List<AutoFixProposal.ProposedRelation> relations = objectMapper.readValue(
                        logEntity.getProposedFixJson(),
                        new TypeReference<List<AutoFixProposal.ProposedRelation>>() {});

                for (AutoFixProposal.ProposedRelation rel : relations) {
                    LineageRelationEntity relationEntity = LineageRelationEntity.builder()
                            .analysisId(conflictAnalysisId)
                            .sourceTable(rel.getSourceTable())
                            .sourceColumn(rel.getSourceColumn())
                            .targetTable(rel.getTargetTable())
                            .targetColumn(rel.getTargetColumn())
                            .relationType(rel.getRelationType())
                            .build();
                    relationMapper.insert(relationEntity);
                }

                logEntity.setFixAction("APPLIED");
                autoFixLogMapper.updateById(logEntity);
                log.info("已应用修复建议: conflictAnalysisId={}", conflictAnalysisId);
            } catch (Exception e) {
                log.error("应用修复建议失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 拒绝修复建议
     *
     * @param conflictAnalysisId CONFLICT 分析记录 ID
     */
    @Transactional
    public void rejectFix(Long conflictAnalysisId) {
        List<AutoFixLogEntity> logs = autoFixLogMapper.selectList(
                new LambdaQueryWrapper<AutoFixLogEntity>()
                        .eq(AutoFixLogEntity::getConflictAnalysisId, conflictAnalysisId)
                        .eq(AutoFixLogEntity::getFixAction, "PENDING"));
        for (AutoFixLogEntity logEntity : logs) {
            logEntity.setFixAction("REJECTED");
            autoFixLogMapper.updateById(logEntity);
        }
    }
}
