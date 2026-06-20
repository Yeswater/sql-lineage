package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.lineage.model.AnalysisContext;
import com.wateryes.sqllineage.domain.lineage.model.ConfidenceLevel;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageResult;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.ParsedASTNode;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.lineage.JSqlParserAdapter;
import com.wateryes.sqllineage.infrastructure.lineage.SqlGlotSidecarClient;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 解析器血缘分析用例——供实时 CDC 等低延迟场景使用，不依赖 AI 大模型
 * <p>
 * 优先 SQLGlot Sidecar，回退 JSqlParser + 规则引擎，结果持久化后返回 analysisId。
 */
@Service
public class ParserLineageAnalysisUseCase {

    private static final Logger log = LoggerFactory.getLogger(ParserLineageAnalysisUseCase.class);

    @Autowired(required = false)
    private SqlGlotSidecarClient sqlGlotSidecarClient;

    @Autowired
    private JSqlParserAdapter jSqlParserAdapter;

    @Autowired
    private RuleEngine ruleEngine;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    /**
     * 使用混合解析引擎分析 SQL 血缘（无 AI 调用）
     *
     * @param sqlText SQL 文本
     * @param dialect 方言，可为空（默认 postgres）
     * @return 含 analysisId 的分析结果
     */
    public SqlLineageResult analyze(String sqlText, String dialect) {
        SqlLineageResult result = analyzeWithoutPersist(sqlText, false, dialect);
        String sqlMd5 = SqlNormalizer.md5(sqlText);
        result.setSqlMd5(sqlMd5);
        result.setOriginalSql(sqlText);
        Long analysisId = persistResult(result);
        if (analysisId == null) {
            analysisId = findAnalysisIdByMd5(sqlMd5);
        }
        result.setAnalysisId(analysisId);
        return result;
    }

    /**
     * 解析器分析（不持久化）——供 StateGraph ParserAnalyze 节点使用
     *
     * @param sqlText   SQL 文本
     * @param hasSchema 是否拥有 schema 元数据
     * @return 血缘分析结果（未持久化）
     */
    public SqlLineageResult analyzeWithoutPersist(String sqlText, boolean hasSchema) {
        return analyzeWithoutPersist(sqlText, hasSchema, "postgres");
    }

    /**
     * 解析器分析（不持久化，指定方言）
     *
     * @param sqlText    SQL 文本
     * @param hasSchema  是否拥有 schema 元数据
     * @param dialect    方言
     * @return 血缘分析结果（未持久化）
     */
    public SqlLineageResult analyzeWithoutPersist(String sqlText, boolean hasSchema, String dialect) {
        String effectiveDialect = dialect != null && !dialect.isBlank() ? dialect : "postgres";
        SqlLineageResult result = trySidecarAnalyze(sqlText, effectiveDialect, hasSchema);
        if (result == null) {
            result = analyzeWithRuleEngine(sqlText, effectiveDialect, hasSchema);
        }
        result.setOriginalSql(sqlText);
        return result;
    }

    private SqlLineageResult trySidecarAnalyze(String sqlText, String dialect, boolean hasSchema) {
        if (sqlGlotSidecarClient == null || !sqlGlotSidecarClient.canHandle(sqlText, dialect)) {
            return null;
        }
        return invokeSidecarAnalyze(sqlText, dialect, hasSchema, "实时分析失败，回退规则引擎");
    }

    /**
     * Sidecar 强制分析（跳过 canHandle 判断），供 JSqlParser 无法解析时的兜底
     */
    private SqlLineageResult trySidecarAnalyzeForced(String sqlText, String dialect, boolean hasSchema) {
        if (sqlGlotSidecarClient == null) {
            return null;
        }
        return invokeSidecarAnalyze(sqlText, dialect, hasSchema, "强制回退分析失败");
    }

    private SqlLineageResult invokeSidecarAnalyze(String sqlText, String dialect, boolean hasSchema, String failLog) {
        try {
            SqlLineageResult result = sqlGlotSidecarClient.analyzeLineage(sqlText, dialect);
            applyParserConfidence(result, hasSchema, true);
            return result;
        } catch (Exception e) {
            log.warn("SQLGlot Sidecar {}: {}", failLog, e.getMessage());
            return null;
        }
    }

    private SqlLineageResult analyzeWithRuleEngine(String sqlText, String dialect, boolean hasSchema) {
        if (!jSqlParserAdapter.canHandle(sqlText, dialect)) {
            SqlLineageResult sidecarFallback = trySidecarAnalyzeForced(sqlText, dialect, hasSchema);
            if (sidecarFallback != null) {
                return sidecarFallback;
            }
            throw new IllegalArgumentException("当前解析器无法处理该 SQL");
        }
        ParsedASTNode ast = jSqlParserAdapter.parse(sqlText, dialect);
        AnalysisContext ctx = AnalysisContext.builder()
                .dialect(dialect)
                .aiEnabled(false)
                .build();
        LineageResult ruleResult = ruleEngine.execute(ast, ctx);
        String stmtType = ast.getStatementType() != null ? ast.getStatementType() : "UNKNOWN";
        SqlLineageResult result = SqlLineageResult.builder()
                .originalSql(sqlText)
                .summary("规则引擎分析: " + stmtType)
                .sqlType(mapSqlType(stmtType))
                .sourceTables(ruleResult.getSourceTables())
                .targetTables(ruleResult.getTargetTables())
                .relations(ruleResult.getRelations())
                .build();
        applyParserConfidence(result, hasSchema, false);
        return result;
    }

    private void applyParserConfidence(SqlLineageResult result, boolean hasSchema, boolean fromSidecar) {
        ConfidenceLevel level;
        if (fromSidecar && result.getConfidence() != null) {
            try {
                level = ConfidenceLevel.valueOf(result.getConfidence());
            } catch (IllegalArgumentException ex) {
                level = hasSchema ? ConfidenceLevel.PARSER_HIGH : ConfidenceLevel.PARSER_MEDIUM;
            }
        } else {
            level = hasSchema ? ConfidenceLevel.PARSER_HIGH : ConfidenceLevel.PARSER_MEDIUM;
        }
        LineageConfidenceSupport.applyToResult(result, level, "parser");
    }

    private String mapSqlType(String statementType) {
        if (statementType == null) {
            return "DQL";
        }
        return switch (statementType.toUpperCase()) {
            case "INSERT", "UPDATE", "DELETE" -> "DML";
            case "CREATE", "ALTER", "DROP", "TRUNCATE" -> "DDL";
            default -> "DQL";
        };
    }

    /**
     * 持久化分析结果（规范化 MD5 去重）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected Long persistResult(SqlLineageResult result) {
        try {
            String sqlText = result.getOriginalSql();
            if (sqlText == null || sqlText.isBlank()) {
                return null;
            }
            String sqlMd5 = SqlNormalizer.md5(sqlText);
            if (existsByMd5(sqlMd5)) {
                Long existingId = findAnalysisIdByMd5(sqlMd5);
                if (existingId != null) {
                    replaceLineageDetails(existingId, result);
                    log.debug("实时 SQL 已存在，已刷新血缘节点: analysisId={}", existingId);
                    return existingId;
                }
                return null;
            }

            LineageAnalysisEntity analysis = LineageAnalysisEntity.builder()
                    .originalSql(sqlText)
                    .summary(result.getSummary())
                    .rawResponse(result.getRawResponse())
                    .sqlType(result.getSqlType())
                    .sqlMd5(sqlMd5)
                    .confidence(result.getConfidence())
                    .parseSource(result.getParseSource())
                    .build();
            analysisMapper.insert(analysis);
            Long analysisId = analysis.getId();
            saveTableNodes(analysisId, result.getSourceTables(), "source");
            saveTableNodes(analysisId, result.getTargetTables(), "target");
            saveRelations(analysisId, result.getRelations());
            log.info("实时血缘分析已持久化: analysisId={}", analysisId);
            return analysisId;
        } catch (Exception e) {
            log.error("实时血缘持久化失败", e);
            return null;
        }
    }

    private void saveTableNodes(Long analysisId, java.util.List<LineageTableNode> nodes, String nodeType) {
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

    private void saveRelations(Long analysisId, java.util.List<LineageRelation> relations) {
        if (relations == null) {
            return;
        }
        List<LineageRelation> persistable = LineagePersistenceSupport.filterPersistable(relations);
        if (persistable.size() < relations.size()) {
            log.debug("跳过 {} 条缺少源/目标表的字段关系, analysisId={}",
                    relations.size() - persistable.size(), analysisId);
        }
        for (LineageRelation relation : persistable) {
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

    private void replaceLineageDetails(Long analysisId, SqlLineageResult result) {
        tableNodeMapper.deleteByAnalysisId(analysisId);
        relationMapper.deleteByAnalysisId(analysisId);
        saveTableNodes(analysisId, result.getSourceTables(), "source");
        saveTableNodes(analysisId, result.getTargetTables(), "target");
        saveRelations(analysisId, result.getRelations());
    }

    private boolean existsByMd5(String sqlMd5) {
        if (sqlMd5 == null || sqlMd5.isBlank()) {
            return false;
        }
        return analysisMapper.selectCount(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getSqlMd5, sqlMd5)
        ) > 0;
    }

    private Long findAnalysisIdByMd5(String sqlMd5) {
        if (sqlMd5 == null || sqlMd5.isBlank()) {
            return null;
        }
        LineageAnalysisEntity entity = analysisMapper.selectOne(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getSqlMd5, sqlMd5)
                        .orderByDesc(LineageAnalysisEntity::getId)
                        .last("LIMIT 1"));
        return entity != null ? entity.getId() : null;
    }
}
