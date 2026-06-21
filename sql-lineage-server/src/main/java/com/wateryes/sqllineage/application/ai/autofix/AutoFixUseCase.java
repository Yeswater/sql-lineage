package com.wateryes.sqllineage.application.ai.autofix;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.lineage.LineageConfidenceSupport;
import com.wateryes.sqllineage.application.lineage.LineageExplainSupport;
import com.wateryes.sqllineage.application.lineage.LineagePersistenceSupport;
import com.wateryes.sqllineage.domain.ai.model.AutoFixProposal;
import com.wateryes.sqllineage.domain.ai.port.AutoFixPort;
import com.wateryes.sqllineage.domain.lineage.model.ConfidenceLevel;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AutoFixLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AutoFixLogMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.ConflictReviewVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ConflictReviewRelationVO;
import com.wateryes.sqllineage.interfaces.rest.dto.LineageAnalysisListVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ManualConflictResolveRequest;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * AI 自动修复用例
 * <p>
 * 职责：
 * 1. 分页查询 CONFLICT 状态的分析记录
 * 2. AI 诊断根因并生成修复建议
 * 3. 采纳建议（写入 lineage_relation）或拒绝
 * 4. 人工诊断（采纳解析器 / 采纳 AI / 忽略冲突）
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
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private AutoFixLogMapper autoFixLogMapper;

    @Autowired
    private AutoFixPort autoFixPort;

    @Autowired
    private ConflictReviewSupport conflictReviewSupport;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 分页查询 CONFLICT 审核列表（含最新审核状态）
     * <p>
     * 范围：当前仍为 CONFLICT 的分析，或曾在 {@code ai_auto_fix_log} 中留下审核记录的分析
     * （人工采纳后置信度已变更，仍可在「已采纳」等筛选项中追溯）。
     *
     * @param page      页码
     * @param size      每页条数
     * @param fixAction 审核状态筛选：ALL / PENDING / APPLIED / REJECTED
     * @return 分页结果
     */
    public IPage<ConflictReviewVO> listConflictReviews(int page, int size, String fixAction) {
        List<LineageAnalysisEntity> allConflicts = loadReviewableAnalyses();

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
     * 加载审核列表候选分析：CONFLICT 或已有审核日志
     */
    private List<LineageAnalysisEntity> loadReviewableAnalyses() {
        List<Long> reviewedAnalysisIds = autoFixLogMapper.selectList(
                        new LambdaQueryWrapper<AutoFixLogEntity>()
                                .select(AutoFixLogEntity::getConflictAnalysisId))
                .stream()
                .map(AutoFixLogEntity::getConflictAnalysisId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        LambdaQueryWrapper<LineageAnalysisEntity> wrapper = new LambdaQueryWrapper<LineageAnalysisEntity>()
                .and(w -> {
                    w.eq(LineageAnalysisEntity::getConfidence, ConfidenceLevel.CONFLICT.name());
                    if (!reviewedAnalysisIds.isEmpty()) {
                        w.or().in(LineageAnalysisEntity::getId, reviewedAnalysisIds);
                    }
                })
                .orderByDesc(LineageAnalysisEntity::getCreatedAt);

        return analysisMapper.selectList(wrapper);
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

    /**
     * 查询单条分析的冲突审核信息（详情页与列表 enrichment 复用）
     *
     * @param analysisId 分析记录 ID
     * @return 审核 VO；记录不存在时返回 null
     */
    public ConflictReviewVO getConflictReview(Long analysisId) {
        if (analysisId == null) {
            return null;
        }
        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            return null;
        }
        return toConflictReviewVO(analysis);
    }

    /**
     * 构建分析历史列表项（含审核状态）
     *
     * @param analysis 分析实体
     * @return 列表 VO
     */
    public LineageAnalysisListVO toAnalysisListVO(LineageAnalysisEntity analysis) {
        LineageAnalysisListVO vo = new LineageAnalysisListVO();
        vo.setId(analysis.getId());
        vo.setOriginalSql(analysis.getOriginalSql());
        vo.setSummary(analysis.getSummary());
        vo.setConfidence(analysis.getConfidence());
        vo.setParseSource(analysis.getParseSource());
        vo.setSqlType(analysis.getSqlType());
        vo.setTaskId(analysis.getTaskId());
        vo.setCreatedAt(analysis.getCreatedAt());

        ConflictReviewVO review = toConflictReviewVO(analysis);
        vo.setFixAction(review.getFixAction());
        vo.setConflictSummary(review.getConflictSummary());
        vo.setConflictCount(review.getConflictDetails() != null ? review.getConflictDetails().size() : 0);
        vo.setReviewRequired(ConfidenceLevel.CONFLICT.name().equals(analysis.getConfidence())
                && "PENDING".equals(review.getFixAction()));
        return vo;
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

        ConflictReviewSupport.ConflictSnapshot snapshot = conflictReviewSupport.buildSnapshot(analysis);
        vo.setConflictDetails(snapshot.safeDetails());
        vo.setParserRelationCount(snapshot.parserRelationCount());
        vo.setAiRelationCount(snapshot.aiRelationCount());
        vo.setConflictSummary(conflictReviewSupport.buildConflictSummary(snapshot.safeDetails()));

        SqlLineageResult parserResult = snapshot.parserResult();
        SqlLineageResult aiResult = snapshot.aiResult();
        if (parserResult != null) {
            vo.setParserSummary(parserResult.getSummary());
            vo.setParserRelations(mapReviewRelations(parserResult.getRelations()));
        } else {
            vo.setParserRelations(Collections.emptyList());
        }
        if (aiResult != null) {
            vo.setAiSummary(aiResult.getSummary());
            vo.setAiRelations(mapReviewRelations(aiResult.getRelations()));
        } else {
            vo.setAiRelations(Collections.emptyList());
        }

        List<AutoFixLogEntity> logs = autoFixLogMapper.selectList(
                new LambdaQueryWrapper<AutoFixLogEntity>()
                        .eq(AutoFixLogEntity::getConflictAnalysisId, analysis.getId())
                        .orderByDesc(AutoFixLogEntity::getId)
                        .last("LIMIT 1"));
        if (ConfidenceLevel.CONFLICT.name().equals(analysis.getConfidence())) {
            vo.setFixAction(logs.isEmpty() ? "PENDING" : logs.get(0).getFixAction());
        } else if (!logs.isEmpty()) {
            vo.setFixAction(logs.get(0).getFixAction());
        } else {
            vo.setFixAction(null);
        }
        return vo;
    }

    /**
     * 分页查询分析历史列表（含审核状态，支持多条件筛选）
     *
     * @param page        页码（1 起）
     * @param size        每页条数
     * @param keyword     SQL / 摘要关键词
     * @param taskId      任务 ID
     * @param confidence  置信度枚举
     * @param parseSource 解析来源
     * @param sqlType     SQL 类型
     * @param fixAction   审核状态：PENDING / APPLIED / REJECTED / NOT_REQUIRED
     * @param today       是否仅今日
     * @return 分页 VO
     */
    public IPage<LineageAnalysisListVO> pageAnalysisList(int page, int size, String keyword, String taskId,
                                                          String confidence, String parseSource, String sqlType,
                                                          String fixAction, Boolean today) {
        LambdaQueryWrapper<LineageAnalysisEntity> wrapper = buildAnalysisListWrapper(
                keyword, taskId, confidence, parseSource, sqlType, today);

        if (StringUtils.hasText(fixAction)) {
            List<LineageAnalysisEntity> entities = analysisMapper.selectList(wrapper);
            List<LineageAnalysisListVO> filtered = entities.stream()
                    .map(this::toAnalysisListVO)
                    .filter(vo -> matchesAnalysisListFixAction(vo, fixAction))
                    .toList();
            return sliceVoPage(filtered, page, size);
        }

        Page<LineageAnalysisEntity> pageParam = new Page<>(page, size);
        IPage<LineageAnalysisEntity> result = analysisMapper.selectPage(pageParam, wrapper);
        Page<LineageAnalysisListVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(this::toAnalysisListVO).toList());
        return voPage;
    }

    private LambdaQueryWrapper<LineageAnalysisEntity> buildAnalysisListWrapper(
            String keyword, String taskId, String confidence, String parseSource, String sqlType, Boolean today) {
        LambdaQueryWrapper<LineageAnalysisEntity> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(LineageAnalysisEntity::getOriginalSql, keyword)
                    .or().like(LineageAnalysisEntity::getSummary, keyword));
        }
        if (StringUtils.hasText(taskId)) {
            wrapper.eq(LineageAnalysisEntity::getTaskId, taskId);
        }
        if (StringUtils.hasText(confidence)) {
            wrapper.eq(LineageAnalysisEntity::getConfidence, confidence);
        }
        if (StringUtils.hasText(parseSource)) {
            wrapper.eq(LineageAnalysisEntity::getParseSource, parseSource);
        }
        if (StringUtils.hasText(sqlType)) {
            wrapper.eq(LineageAnalysisEntity::getSqlType, sqlType);
        }
        if (Boolean.TRUE.equals(today)) {
            wrapper.ge(LineageAnalysisEntity::getCreatedAt,
                    java.time.LocalDateTime.of(java.time.LocalDate.now(), java.time.LocalTime.MIN));
        }
        wrapper.orderByDesc(LineageAnalysisEntity::getCreatedAt);
        return wrapper;
    }

    private boolean matchesAnalysisListFixAction(LineageAnalysisListVO vo, String fixAction) {
        return fixAction.equalsIgnoreCase(resolveListFixAction(vo));
    }

    /**
     * 列表审核状态：冲突待审 / 已采纳 / 已忽略 / 无需审核
     */
    private String resolveListFixAction(LineageAnalysisListVO vo) {
        if (ConfidenceLevel.CONFLICT.name().equals(vo.getConfidence())) {
            return vo.getFixAction() != null ? vo.getFixAction() : "PENDING";
        }
        if ("APPLIED".equals(vo.getFixAction()) || "REJECTED".equals(vo.getFixAction())) {
            return vo.getFixAction();
        }
        return "NOT_REQUIRED";
    }

    private <T> IPage<T> sliceVoPage(List<T> all, int page, int size) {
        int from = Math.max(0, (page - 1) * size);
        int to = Math.min(from + size, all.size());
        List<T> records = from >= all.size() ? List.of() : all.subList(from, to);
        Page<T> voPage = new Page<>(page, size, all.size());
        voPage.setRecords(records);
        return voPage;
    }

    /**
     * 将字段关系映射为审核对比 VO
     */
    private List<ConflictReviewRelationVO> mapReviewRelations(List<LineageRelation> relations) {
        if (relations == null || relations.isEmpty()) {
            return Collections.emptyList();
        }
        return relations.stream().map(rel -> {
            ConflictReviewRelationVO item = new ConflictReviewRelationVO();
            item.setSourceTable(rel.getSourceTable());
            item.setSourceColumn(rel.getSourceColumn());
            item.setTargetTable(rel.getTargetTable());
            item.setTargetColumn(rel.getTargetColumn());
            item.setRelationType(rel.getRelationType());
            item.setConfidence(rel.getConfidence());
            item.setParseSource(rel.getParseSource());
            item.setExplainSummary(LineageExplainSupport.buildExplainSummary(
                    rel.getConfidence(), rel.getParseSource(), rel.getRelationType()));
            return item;
        }).collect(Collectors.toList());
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
     * 人工诊断冲突——采纳解析器、采纳 AI 或忽略
     *
     * @param conflictAnalysisId CONFLICT 分析记录 ID
     * @param request            人工裁决请求
     */
    @Transactional
    public void manualResolve(Long conflictAnalysisId, ManualConflictResolveRequest request) {
        if (request == null || !StringUtils.hasText(request.getResolution())) {
            throw new IllegalArgumentException("请指定人工裁决方式：PARSER / AI / REJECT");
        }
        String resolution = request.getResolution().trim().toUpperCase();
        LineageAnalysisEntity analysis = analysisMapper.selectById(conflictAnalysisId);
        if (analysis == null) {
            throw new IllegalArgumentException("分析记录不存在: " + conflictAnalysisId);
        }

        ConflictReviewSupport.ConflictSnapshot snapshot = conflictReviewSupport.buildSnapshot(analysis);
        String comment = StringUtils.hasText(request.getComment()) ? request.getComment().trim() : "";

        switch (resolution) {
            case "PARSER" -> applyManualSide(conflictAnalysisId, analysis, snapshot.parserResult(),
                    ConfidenceLevel.PARSER_HIGH, "parser",
                    "人工诊断：采纳解析器结果" + suffixComment(comment));
            case "AI" -> applyManualSide(conflictAnalysisId, analysis, snapshot.aiResult(),
                    ConfidenceLevel.AI_MEDIUM, "ai",
                    "人工诊断：采纳 AI 结果" + suffixComment(comment));
            case "REJECT" -> insertManualLog(conflictAnalysisId,
                    "人工诊断：忽略冲突" + suffixComment(comment), "REJECTED", null);
            default -> throw new IllegalArgumentException("不支持的裁决方式: " + resolution);
        }
    }

    private void applyManualSide(Long conflictAnalysisId,
                                 LineageAnalysisEntity analysis,
                                 SqlLineageResult chosen,
                                 ConfidenceLevel confidence,
                                 String parseSource,
                                 String rootCause) {
        if (chosen == null) {
            throw new IllegalArgumentException("所选侧无可用血缘结果，请确认已持久化 parser/AI 原始 JSON");
        }
        SqlLineageResult applied = SqlLineageResult.builder()
                .originalSql(analysis.getOriginalSql())
                .summary(chosen.getSummary() != null ? chosen.getSummary() : analysis.getSummary())
                .sqlType(chosen.getSqlType() != null ? chosen.getSqlType() : analysis.getSqlType())
                .sourceTables(chosen.getSourceTables())
                .targetTables(chosen.getTargetTables())
                .relations(chosen.getRelations())
                .parseSource(parseSource)
                .confidence(confidence.name())
                .build();
        LineageConfidenceSupport.applyToResult(applied, confidence, parseSource);

        replaceLineageDetails(conflictAnalysisId, applied);

        analysis.setConfidence(confidence.name());
        analysis.setParseSource(parseSource);
        analysis.setSummary(applied.getSummary());
        analysis.setSqlType(applied.getSqlType());
        analysisMapper.updateById(analysis);

        insertManualLog(conflictAnalysisId, rootCause, "APPLIED", BigDecimal.valueOf(100));
        log.info("人工诊断已应用: conflictAnalysisId={}, side={}", conflictAnalysisId, parseSource);
    }

    private void insertManualLog(Long conflictAnalysisId, String rootCause, String fixAction, BigDecimal confidence) {
        AutoFixLogEntity logEntity = AutoFixLogEntity.builder()
                .conflictAnalysisId(conflictAnalysisId)
                .rootCause(rootCause)
                .proposedFixJson("[]")
                .confidence(confidence)
                .fixAction(fixAction)
                .build();
        autoFixLogMapper.insert(logEntity);
    }

    private static String suffixComment(String comment) {
        return comment.isBlank() ? "" : "（" + comment + "）";
    }

    private void replaceLineageDetails(Long analysisId, SqlLineageResult result) {
        tableNodeMapper.deleteByAnalysisId(analysisId);
        relationMapper.deleteByAnalysisId(analysisId);
        saveTableNodes(analysisId, result.getSourceTables(), "source");
        saveTableNodes(analysisId, result.getTargetTables(), "target");
        saveRelations(analysisId, result.getRelations());
    }

    private void saveTableNodes(Long analysisId, List<LineageTableNode> nodes, String nodeType) {
        if (nodes == null) {
            return;
        }
        for (LineageTableNode node : nodes) {
            LineageTableNodeEntity entity = LineageTableNodeEntity.builder()
                    .analysisId(analysisId)
                    .tableName(node.getTableName())
                    .alias(node.getAlias())
                    .nodeType(nodeType)
                    .columns(node.getColumns() != null ? String.join(",", node.getColumns()) : null)
                    .build();
            tableNodeMapper.insert(entity);
        }
    }

    private void saveRelations(Long analysisId, List<LineageRelation> relations) {
        if (relations == null) {
            return;
        }
        for (LineageRelation relation : LineagePersistenceSupport.filterPersistable(relations)) {
            LineageRelationEntity entity = LineageRelationEntity.builder()
                    .analysisId(analysisId)
                    .sourceTable(relation.getSourceTable())
                    .sourceColumn(relation.getSourceColumn())
                    .targetTable(relation.getTargetTable())
                    .targetColumn(relation.getTargetColumn())
                    .relationType(relation.getRelationType())
                    .confidence(relation.getConfidence())
                    .parseSource(relation.getParseSource())
                    .build();
            relationMapper.insert(entity);
        }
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
